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
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final ShipmentFacade shipments;

    public List<Quote> quotes(long vendor, long id) {
        return shipments.quotes(parcel(vendor,id,false));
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
