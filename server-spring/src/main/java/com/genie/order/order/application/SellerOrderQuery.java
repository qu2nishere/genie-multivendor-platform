package com.genie.order.order.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SellerOrderQuery {
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public record Listing(Page<JsonNode> page, Map<String, Long> counts) {}

    private static final String SOURCE = """
            with seller_orders as (
                select o.*, cp.full_name, cp.avatar_url,
                    case when o.status = 'PENDING_PAYMENT' or (o.status = 'PAID' and delivered_at is null) then 'NEW'
                         when o.status in ('CONFIRMED','PREPARING') then 'TO_PREPARE'
                         when o.status in ('READY_FOR_PICKUP','DELIVERING','DELIVERY_FAILED') then 'SHIPPING'
                         when o.status in ('DELIVERED','PAID','COMPLETED') then 'DELIVERED'
                         when o.status in ('AUTO_CANCELLED','CANCELLED','CANCELLED_BY_VENDOR') then 'CANCELLED'
                         else 'RETURNS' end as tab
                from orders o left join customer_profiles cp on cp.user_id = o.customer_id
                where o.vendor_id = ? and (o.status <> 'PENDING_PAYMENT' or o.payment_method = 'COD')
                  and position(immutable_unaccent(lower(?)) in
                       immutable_unaccent(lower(concat(o.order_code,' ',cp.full_name)))) > 0
            )
            """;
    private static final String VIEW = """
            select jsonb_build_object(
                'id',o.id,'code',order_code,'status',case tab when 'TO_PREPARE' then o.status
                     when 'SHIPPING' then 'DELIVERING' else tab end,
                'order_status',o.status,'created_at',o.created_at,'confirmed_at',confirmed_at,
                'auto_confirmed',auto_confirmed,'ready_for_pickup_at',ready_for_pickup_at,
                'shipping_expected_at',shipping_expected_at,'delivered_at',delivered_at,'cancelled_at',cancelled_at,
                'buyer_note',buyer_note,'reject_reason',cancel_reason,'grand_total',grand_total,
                'payment_method',payment_method,'shipping_address',shipping_address_snapshot_json,
                'ship_to',shipping_address_snapshot_json->>'full_address',
                'customer',jsonb_build_object('id',customer_id,'name',coalesce(full_name,
                    shipping_address_snapshot_json->>'recipient_name'),'avatar_url',avatar_url),
                'items',coalesce((select jsonb_agg(jsonb_build_object('product_name',product_name_snapshot,
                    'variant_name',sku_snapshot,'quantity',quantity,'unit_price',unit_price) order by i.id)
                    from order_items i where i.order_id=o.id),'[]'::jsonb),
                'shipment',(select jsonb_build_object('carrier',carrier_type,'tracking_code',tracking_code,
                    'status',s.status,'carrier_status_text',s.status) from shipment_trackings s
                    where s.order_id=o.id and direction='OUTBOUND' limit 1))
            from seller_orders o
            """;

    public Listing list(long vendor, String tab, String q, String sort, int page, int size) {
        var paging = PageRequest.of(Math.max(1, page)-1, Math.clamp(size, 1, 100));
        var counts = new LinkedHashMap<String, Long>();
        jdbc.query(SOURCE + "select tab,count(*) from seller_orders group by tab",
                rs -> { counts.put(rs.getString(1), rs.getLong(2)); }, vendor, q);
        counts.put("ALL", counts.values().stream().mapToLong(Long::longValue).sum());
        counts.put("DELIVERING", counts.getOrDefault("SHIPPING", 0L));
        String filter = tab.equals("DELIVERING") ? "SHIPPING" : tab;
        String direction = "OLDEST".equals(sort) ? "asc" : "desc";
        var items = jdbc.query(SOURCE + VIEW + " where (?='ALL' or tab=?) order by created_at " + direction
                + ", id " + direction + " limit ? offset ?", (rs,n) -> parse(rs.getString(1)),
                vendor, q, filter, filter, paging.getPageSize(), paging.getOffset());
        return new Listing(new PageImpl<>(items, paging, counts.getOrDefault(filter,0L)), counts);
    }

    public JsonNode detail(long vendor, long id) {
        return jdbc.query(SOURCE + VIEW + " where id=?", (rs,n) -> parse(rs.getString(1)), vendor, "", id)
                .stream().findFirst().orElseThrow(() -> new BusinessException(ErrorCode.SELLER_ORDER_NOT_FOUND));
    }

    private JsonNode parse(String value) {
        try { return json.readTree(value); }
        catch (com.fasterxml.jackson.core.JsonProcessingException e) { throw new IllegalStateException(e); }
    }
}
