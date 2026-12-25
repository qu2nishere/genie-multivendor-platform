// Read-model danh sách / chi tiết đơn của shop (API_SPEC 10.3; plan C4 D4, H03.01)
package com.genie.order.order.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * JSON dựng sẵn bằng {@code jsonb_build_object} (khuôn API 10.3, web {@code seller-orders/order.dto.ts}). Tab (D4):
 * {@code NEW} (online {@code PAID} chưa giao + COD chờ), {@code TO_PREPARE}, {@code SHIPPING} (web gọi {@code DELIVERING}),
 * {@code DELIVERED} (gồm COD đã đối soát {@code PAID} có {@code delivered_at}), {@code RETURNS}, {@code CANCELLED}.
 * Lọc theo ngày đặt (giờ Việt Nam) áp cho cả danh sách lẫn số trên các tab.
 * Đơn online chưa trả tiền không hiện với shop. Tìm theo mã đơn / tên khách, bỏ dấu ({@code immutable_unaccent} — V21).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SellerOrderQuery {

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final HandoverPolicy handover;
    private final Clock clock;

    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    public record Listing(Page<JsonNode> page, Map<String, Long> counts) {
    }

    /** Khoảng ngày đặt đơn: {@code from} tính cả, {@code until} không tính; {@code null} = không giới hạn. */
    public record Placed(OffsetDateTime from, OffsetDateTime until) {

        public static final Placed ANY = new Placed(null, null);

        /** Ngày {@code yyyy-MM-dd} giờ Việt Nam, tính cả hai đầu. Sai định dạng / {@code to} trước {@code from} → {@code 422}. */
        public static Placed between(String from, String to) {
            LocalDate f = day("from", from);
            LocalDate t = day("to", to);
            if (f != null && t != null && t.isBefore(f)) {
                throw InvalidRequestException.of("to", "INVALID_RANGE", to, "Ngày kết thúc không được trước ngày bắt đầu.");
            }
            return new Placed(f == null ? null : f.atStartOfDay(VN).toOffsetDateTime(),
                    t == null ? null : t.plusDays(1).atStartOfDay(VN).toOffsetDateTime());
        }

        private static LocalDate day(String field, String value) {
            if (value == null || value.isBlank()) {
                return null;
            }
            try {
                return LocalDate.parse(value.trim());
            } catch (DateTimeParseException e) {
                throw InvalidRequestException.of(field, "INVALID_FORMAT", value, "Ngày có dạng YYYY-MM-DD.");
            }
        }
    }

    private static final String SOURCE = """
            WITH seller_orders AS (
                SELECT o.*, cp.full_name, cp.avatar_url,
                       CASE WHEN o.status = 'PENDING_PAYMENT' OR (o.status = 'PAID' AND o.delivered_at IS NULL) THEN 'NEW'
                            WHEN o.status IN ('CONFIRMED', 'PREPARING') THEN 'TO_PREPARE'
                            WHEN o.status IN ('READY_FOR_PICKUP', 'DELIVERING', 'DELIVERY_FAILED') THEN 'SHIPPING'
                            WHEN o.status IN ('DELIVERED', 'PAID', 'COMPLETED') THEN 'DELIVERED'
                            WHEN o.status IN ('AUTO_CANCELLED', 'CANCELLED', 'CANCELLED_BY_VENDOR') THEN 'CANCELLED'
                            ELSE 'RETURNS' END AS tab
                FROM orders o
                LEFT JOIN customer_profiles cp ON cp.user_id = o.customer_id
                WHERE o.vendor_id = ? AND (o.status <> 'PENDING_PAYMENT' OR o.payment_method = 'COD')
                  AND position(immutable_unaccent(lower(?))
                               IN immutable_unaccent(lower(concat(o.order_code, ' ', cp.full_name)))) > 0
                  AND o.created_at >= COALESCE(CAST(? AS TIMESTAMPTZ), '-infinity')
                  AND o.created_at < COALESCE(CAST(? AS TIMESTAMPTZ), 'infinity')
            )
            """;

    private static final String VIEW = """
            SELECT jsonb_build_object(
                'id', o.id, 'code', o.order_code,
                'status', CASE WHEN o.status = 'RETURNED_AWAITING_ACTION' THEN 'RETURN_PENDING'
                               WHEN tab = 'TO_PREPARE' THEN o.status WHEN tab = 'SHIPPING' THEN 'DELIVERING' ELSE tab END,
                'return_decision_due_at', o.return_decision_due_at,
                'order_status', o.status, 'created_at', o.created_at, 'confirmed_at', o.confirmed_at,
                'auto_confirmed', o.auto_confirmed, 'ready_for_pickup_at', o.ready_for_pickup_at,
                'shipping_expected_at', o.shipping_expected_at,
                'handover_final_notice_at', o.handover_final_notice_at, 'delivered_at', o.delivered_at,
                'cancelled_at', o.cancelled_at, 'buyer_note', o.buyer_note,
                'cancel_reason', o.cancel_reason, 'cancel_note', o.cancel_note, 'cancelled_by', o.cancelled_by,
                'lost_parcel', (SELECT jsonb_build_object('status', CASE WHEN c.status = 'PENDING_REVIEW' THEN 'VERIFYING'
                                                                    ELSE 'CONFIRMED' END, 'reported_at', c.created_at)
                                FROM carrier_claims c WHERE c.order_id = o.id AND c.kind = 'LOST_OUTBOUND'
                                  AND c.status <> 'DISMISSED' ORDER BY c.id DESC LIMIT 1),
                'grand_total', o.grand_total, 'payment_method', o.payment_method,
                'shipping_carrier', o.shipping_carrier,
                'shipping_address', o.shipping_address_snapshot_json,
                'ship_to', o.shipping_address_snapshot_json ->> 'full_address',
                'customer', jsonb_build_object('id', o.customer_id,
                    'name', coalesce(o.full_name, o.shipping_address_snapshot_json ->> 'recipient_name'),
                    'avatar_url', o.avatar_url),
                'items', coalesce((SELECT jsonb_agg(jsonb_build_object('product_name', i.product_name_snapshot,
                                      'variant_name', coalesce(i.variant_name_snapshot, i.sku_snapshot),
                                      'sku', i.sku_snapshot, 'quantity', i.quantity, 'unit_price', i.unit_price)
                                      ORDER BY i.id)
                                   FROM order_items i WHERE i.order_id = o.id), '[]'::jsonb),
                'shipment', (SELECT jsonb_build_object('carrier', s.carrier_type, 'tracking_code', s.tracking_code,
                                 'status', s.status, 'carrier_status_text', s.status)
                             FROM shipment_trackings s
                             WHERE s.order_id = o.id AND s.direction = 'OUTBOUND' ORDER BY s.id DESC LIMIT 1),
                'previous_shipments', (SELECT jsonb_agg(jsonb_build_object('carrier', s.carrier_type,
                                           'tracking_code', s.tracking_code, 'status', s.status) ORDER BY s.id)
                                       FROM shipment_trackings s
                                       WHERE s.order_id = o.id AND s.direction = 'OUTBOUND'
                                         AND s.id < (SELECT max(x.id) FROM shipment_trackings x
                                                     WHERE x.order_id = o.id AND x.direction = 'OUTBOUND')),
                'redelivery_fee', (SELECT COALESCE(SUM(s.shipping_fee_actual), 0) FROM shipment_trackings s
                                   WHERE s.order_id = o.id AND s.direction = 'OUTBOUND'
                                     AND s.id > (SELECT min(x.id) FROM shipment_trackings x
                                                 WHERE x.order_id = o.id AND x.direction = 'OUTBOUND')),
                'money', (SELECT jsonb_build_object('subtotal', o.sub_total, 'shop_discount', o.discount_amount,
                              'refunded', e.refunded_amount, 'gross_amount', e.gross_amount,
                              'commission', e.commission_fee, 'shop_shipping', e.shop_shipping_subsidy,
                              'return_shipping', e.return_shipping_charge, 'net_amount', e.net_amount,
                              'escrow_status', CASE WHEN e.status = 'REFUNDED' AND e.gateway_funded_amount = 0 AND e.cod_funded_amount = 0 THEN 'CLOSED_UNFUNDED' ELSE e.status END)
                          FROM escrow_ledgers e WHERE e.order_id = o.id),
                'refund', (SELECT jsonb_build_object('status', r.status, 'amount', r.refund_amount, 'reason', r.reason)
                           FROM refund_requests r WHERE r.order_id = o.id ORDER BY r.id DESC LIMIT 1),
                'restocked', o.status = 'RETURNED_TO_VENDOR' OR (o.status = 'REFUNDED' AND o.delivered_at IS NULL))
            FROM seller_orders o
            """;

    /** Đơn trễ hạn bàn giao lên đầu để shop thấy trước (policy 10.7). */
    private static final String OVERDUE_FIRST = "(status IN ('CONFIRMED', 'PREPARING') AND "
            + "coalesce(shipping_expected_at, confirmed_at + make_interval(secs => ?)) <= ?) IS TRUE DESC";

    public Listing list(long vendorId, String tab, String q, Placed placed, String sort, int page, int size) {
        PageRequest paging = PageRequest.of(Math.max(1, page) - 1, Math.clamp(size, 1, 100));
        Map<String, Long> counts = new LinkedHashMap<>();
        jdbc.query(SOURCE + "SELECT tab, count(*) FROM seller_orders GROUP BY tab",
                rs -> {
                    counts.put(rs.getString(1), rs.getLong(2));
                }, vendorId, q, placed.from(), placed.until());
        counts.put("ALL", counts.values().stream().mapToLong(Long::longValue).sum());
        counts.put("DELIVERING", counts.getOrDefault("SHIPPING", 0L));   // tên tab phía web
        String filter = "DELIVERING".equals(tab) ? "SHIPPING" : tab;
        String direction = "OLDEST".equals(sort) ? "ASC" : "DESC";       // chỉ 2 giá trị cố định — không ghép chuỗi người dùng
        var items = jdbc.query(SOURCE + VIEW + " WHERE (? = 'ALL' OR tab = ?) ORDER BY "
                        + OVERDUE_FIRST + ", created_at " + direction + ", id " + direction + " LIMIT ? OFFSET ?",
                (rs, n) -> parse(rs.getString(1)), vendorId, q, placed.from(), placed.until(), filter,
                filter, handover.window().toSeconds(), OffsetDateTime.now(clock), paging.getPageSize(), paging.getOffset());
        return new Listing(new PageImpl<>(items, paging, counts.getOrDefault(filter, 0L)), counts);
    }

    /** Đơn không thuộc shop → {@code 404 GNE-ORD-4041}. */
    public JsonNode detail(long vendorId, long id) {
        return jdbc.query(SOURCE + VIEW + " WHERE id = ?", (rs, n) -> parse(rs.getString(1)), vendorId, "", null,
                null, id)
                .stream().findFirst().orElseThrow(() -> new BusinessException(ErrorCode.SELLER_ORDER_NOT_FOUND));
    }

    private JsonNode parse(String value) {
        try {
            ObjectNode o = (ObjectNode) json.readTree(value);
            o.set("handover", json.valueToTree(handover.view(o.path("order_status").asText(), time(o, "shipping_expected_at"),
                    time(o, "confirmed_at"), time(o, "handover_final_notice_at"), OffsetDateTime.now(clock))));
            o.remove("handover_final_notice_at");
            return o;
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static OffsetDateTime time(JsonNode o, String field) {
        return o.path(field).isTextual() ? OffsetDateTime.parse(o.path(field).asText()) : null;
    }
}
