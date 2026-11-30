package com.genie.order.order.application;

import com.genie.common.error.*;
import com.genie.common.idempotency.IdempotencyStore;
import com.genie.common.security.ClientInfo;
import com.genie.order.order.domain.*;
import com.genie.shipping.carrier.application.CarrierGateway.*;
import com.genie.shipping.shipment.application.ShipmentFacade;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class SellerShipments {
    private final SellerOrderQuery query;
    private final com.genie.shipping.shipment.application.WaybillPdfRenderer pdf;
    private final OrderRepository orders;
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final ShipmentFacade shipments;
    private final OrderLifecycleService lifecycle;
    private final TransactionTemplate tx;
    private final IdempotencyStore keys;
    private final Clock clock;

    public List<Quote> quotes(long vendor, long id) {
        return shipments.quotes(parcel(vendor,id,false));
    }

    public Waybill create(long vendor,long id,String carrier,String key, ClientInfo client) {
        String scope = "shipment-" + id;
        if (keys.begin(scope,vendor,key).isPresent()) return existing(vendor,id);
        OffsetDateTime lease = OffsetDateTime.now(clock).plusMinutes(2);
        try {
            var parcel = tx.execute(status -> {
                var order = owned(vendor,id);
                var p = parcel(vendor,id,true);
                if (order.getShipmentClaimUntil()!=null && order.getShipmentClaimUntil().isAfter(OffsetDateTime.now(clock)))
                    throw new BusinessException(ErrorCode.SHIPMENT_EXISTS);
                order.setShipmentClaimUntil(lease);
                return p;
            });
            Waybill result;
            try { result = shipments.create(parcel,carrier); }
            catch (RuntimeException ex) {
                jdbc.update("update orders set shipment_claim_until=null where id=? and shipment_claim_until=?",id,lease);
                throw ex;
            }
            tx.executeWithoutResult(status -> {
                var order = owned(vendor,id);
                if (order.getStatus()!=OrderStatus.PREPARING) throw new BusinessException(ErrorCode.SHIPMENT_EXISTS);
                jdbc.update("""
                        insert into shipment_trackings(order_id,direction,tracking_code,carrier_type,carrier_order_id,
                            status,shipping_fee_actual) values (?,'OUTBOUND',?,?,?,'AWAITING_PICKUP',?)
                        """, id,result.trackingCode(),result.carrier(),result.trackingCode(),result.fee());
                lifecycle.handedOver(vendor,id,result.trackingCode(),client);
            });
            keys.complete(scope,vendor,key,result.trackingCode());
            return result;
        } catch (RuntimeException e) {
            keys.abort(scope,vendor,key);
            throw e;
        }
    }

    private Order owned(long vendor,long id) {
        return orders.lockForVendor(id,vendor).orElseThrow(() -> new BusinessException(ErrorCode.SELLER_ORDER_NOT_FOUND));
    }

    public byte[] label(long vendor,long id) {
        var shipment = existing(vendor,id);
        var detail = query.detail(vendor,id);
        var address = detail.path("shipping_address");
        var lines = new ArrayList<String>();
        lines.add("Đơn hàng " + detail.path("code").asText());
        jdbc.query("""
                select shop_name,pickup_phone,pickup_address_line,pickup_ward,pickup_province
                from vendor_profiles where user_id=?
                """, rs -> {
                    lines.add("Người gửi: " + rs.getString(1) + " " + java.util.Objects.toString(rs.getString(2),""));
                    lines.add(String.join(", ",java.util.stream.Stream.of(rs.getString(3),rs.getString(4),rs.getString(5))
                            .filter(Objects::nonNull).toList()));
                }, vendor);
        lines.add("Người nhận: " + address.path("recipient_name").asText());
        String phone = address.path("phone_number").asText();
        lines.add(phone.length()>6 ? phone.substring(0,3) + "****" + phone.substring(phone.length()-3) : "***");
        lines.add(address.path("full_address").asText());
        for (var item : detail.path("items")) lines.add(item.path("quantity").asText()+" × "+item.path("product_name").asText());
        if ("COD".equals(detail.path("payment_method").asText())) lines.add("Thu hộ: " + detail.path("grand_total").asLong() + " ₫");
        return pdf.render(shipment.trackingCode(),lines);
    }

    public Waybill existing(long vendor,long id) {
        return jdbc.query("""
                select s.carrier_type,s.tracking_code,s.shipping_fee_actual from shipment_trackings s
                join orders o on o.id=s.order_id where o.vendor_id=? and o.id=? and direction='OUTBOUND'
                """,(rs,n)->new Waybill(rs.getString(1),rs.getString(2),rs.getLong(3)),vendor,id)
                .stream().findFirst().orElseThrow(() -> new BusinessException(ErrorCode.SELLER_ORDER_NOT_FOUND));
    }

    private Parcel parcel(long vendor,long id,boolean creating) {
        var rows = jdbc.query("""
                select o.*,v.ghn_shop_id,v.pickup_province_id from orders o join vendor_profiles v on v.user_id=o.vendor_id
                where o.id=? and o.vendor_id=?
                """,(rs,n)-> {
                    if (!"PREPARING".equals(rs.getString("status"))) {
                        throw new BusinessException(creating && rs.getString("ghn_order_code")!=null
                                ? ErrorCode.SHIPMENT_EXISTS : ErrorCode.ORDER_CANNOT_CANCEL);
                    }
                    var items = new ArrayList<Item>();
                    int[] dimensions = {0,0,0,0};
                    jdbc.query("""
                            select i.product_name_snapshot,i.quantity,p.weight,p.length,p.width,p.height
                            from order_items i join product_variants pv on pv.id=i.product_variant_id
                            join products p on p.id=pv.product_id where i.order_id=? order by i.id
                            """, item -> {
                                int qty = item.getInt(2);
                                items.add(new Item(item.getString(1),qty));
                                dimensions[0] += qty * positive(item.getDouble(3),500);
                                dimensions[1] = Math.max(dimensions[1],positive(item.getDouble(4),20));
                                dimensions[2] = Math.max(dimensions[2],positive(item.getDouble(5),15));
                                dimensions[3] += qty * positive(item.getDouble(6),10);
                            },id);
                    try {
                        var address = json.readTree(rs.getString("shipping_address_snapshot_json"));
                        return new Parcel(id,vendor,rs.getString("order_code"),rs.getObject("ghn_shop_id",Integer.class),
                            rs.getObject("pickup_province_id",Integer.class),address.path("province_id").asInt(),address,
                            dimensions[0],dimensions[1],dimensions[2],dimensions[3],
                            "COD".equals(rs.getString("payment_method")) ? rs.getLong("grand_total") : 0,
                            rs.getLong("shipping_fee"),items);
                    } catch (com.fasterxml.jackson.core.JsonProcessingException e) { throw new IllegalStateException(e); }
                },id,vendor);
        return rows.stream().findFirst().orElseThrow(() -> new BusinessException(ErrorCode.SELLER_ORDER_NOT_FOUND));
    }

    private static int positive(double value,int fallback) { return value > 0 ? (int)Math.ceil(value) : fallback; }
}
