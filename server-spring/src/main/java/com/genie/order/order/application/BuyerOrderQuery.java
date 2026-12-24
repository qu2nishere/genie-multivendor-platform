// Đơn mua của khách — read-model JDBC cho API 7.1 / 7.2 (UC-ORD-09; plan 2026-11-30 C5 Q3–Q5, mục 3.3)
package com.genie.order.order.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.catalog.product.application.VariantFacade;
import com.genie.common.api.CursorPage;
import com.genie.common.domain.RefundClosure;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Đọc thẳng {@code orders}, {@code order_items}, {@code checkout_sessions}, {@code vendor_profiles} và — bằng SQL, không import
 * module — {@code shipment_trackings}, {@code shipment_events}, {@code refund_requests} (Q15). Ký quỹ qua cổng
 * {@link OrderEscrowGateway}. Ảnh / slug / tên phân loại qua {@link VariantFacade#lines} (cùng luật ảnh với giỏ).
 */
@Component
public class BuyerOrderQuery {

    static final int DEFAULT_LIMIT = 10;
    static final int MAX_LIMIT = 50;

    /** Nhóm tab của khách — API_SPEC 16.3. Điều kiện SQL trên bí danh {@code o}. */
    public enum StatusGroup {
        TO_PAY("o.status = 'PENDING_PAYMENT'"),
        SHIPPING("(o.status IN ('CONFIRMED', 'PREPARING', 'READY_FOR_PICKUP', 'DELIVERING', 'DELIVERY_FAILED') "
                + "OR (o.status = 'PAID' AND NOT (o.payment_method = 'COD' AND o.delivered_at IS NOT NULL)))"),
        TO_RECEIVE("(o.status = 'DELIVERED' OR (o.status = 'PAID' AND o.payment_method = 'COD' "
                + "AND o.delivered_at IS NOT NULL))"),
        COMPLETED("o.status = 'COMPLETED'"),
        RETURN("o.status IN ('RETURN_REQUESTED', 'RETURN_APPROVED', 'RETURN_REJECTED', 'RETURNING', "
                + "'RETURNED_AWAITING_ACTION', 'RETURNED_TO_VENDOR', 'PARTIALLY_REFUNDED', 'REFUNDED')"),
        CANCELLED("o.status IN ('CANCELLED', 'CANCELLED_BY_VENDOR', 'AUTO_CANCELLED')");

        final String sql;

        StatusGroup(String sql) {
            this.sql = sql;
        }

        public static StatusGroup parse(String value) {
            if (value == null || value.isBlank()) {
                return null;
            }
            try {
                return valueOf(value.trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                throw InvalidRequestException.of("status_group", "INVALID", value, "Nhóm trạng thái không hợp lệ.");
            }
        }
    }

    private static final String SELECT = """
            SELECT o.id, o.order_code, o.checkout_session_id, o.status, o.payment_method, o.customer_id, o.vendor_id,
                   o.sub_total, o.shipping_fee, o.discount_amount, o.platform_discount_amount, o.shipping_discount_amount,
                   o.coin_discount_amount, o.grand_total, o.created_at, o.payment_confirmed_at, o.confirmed_at,
                   o.ready_for_pickup_at, o.delivered_at, o.customer_confirmed_at, o.completed_at, o.cancelled_at,
                   o.cancelled_by, o.cancel_reason, o.buyer_note, o.is_reviewed, o.shipping_address_snapshot_json,
                   o.return_decision_due_at, o.shipping_expected_at, o.handover_final_notice_at,
                   s.expires_at AS session_expires_at,
                   vp.id AS shop_id, vp.shop_name, COALESCE(vp.is_mall, FALSE) AS is_mall,
                   EXISTS (SELECT 1 FROM shipment_trackings t WHERE t.order_id = o.id AND t.direction = 'OUTBOUND'
                             AND t.status <> 'RETURNED')
                       AS has_shipment,
                   EXISTS (SELECT 1 FROM refund_requests r WHERE r.order_id = o.id AND r.status IN
                       """ + OrderReadFacts.OPEN_REFUND_STATUSES + """
            ) AS open_refund,
                   EXISTS (SELECT 1 FROM refund_requests r WHERE r.order_id = o.id) AS any_refund
            FROM orders o
            LEFT JOIN checkout_sessions s ON s.id = o.checkout_session_id
            LEFT JOIN vendor_profiles vp ON vp.user_id = o.vendor_id
            """;

    private final JdbcTemplate jdbc;
    private final VariantFacade variants;
    private final OrderEscrowGateway escrow;
    private final HandoverPolicy handover;
    private final ObjectMapper json;
    private final Clock clock;

    public BuyerOrderQuery(JdbcTemplate jdbc, VariantFacade variants, OrderEscrowGateway escrow, ObjectMapper json,
                           Clock clock,
                           HandoverPolicy handover) {
        this.handover = handover;
        this.jdbc = jdbc;
        this.variants = variants;
        this.escrow = escrow;
        this.json = json;
        this.clock = clock;
    }

    /** Một dòng đơn đọc từ CSDL. */
    record Row(long id, String code, Long sessionId, String status, String paymentMethod, long customerId, long vendorUserId,
               long subTotal, long shippingFee, long discount, long platformDiscount, long shippingDiscount,
               long coinDiscount, long grandTotal, OffsetDateTime createdAt, OffsetDateTime paymentConfirmedAt,
               OffsetDateTime confirmedAt, OffsetDateTime readyForPickupAt, OffsetDateTime deliveredAt,
               OffsetDateTime customerConfirmedAt, OffsetDateTime completedAt, OffsetDateTime cancelledAt,
               String cancelledBy, String cancelReason, String buyerNote, boolean reviewed, String addressJson,
               OffsetDateTime sessionExpiresAt, Long shopId, String shopName, boolean mall, boolean hasShipment,
               boolean openRefund, boolean anyRefund, OffsetDateTime returnDecisionDueAt,
               OffsetDateTime shippingExpectedAt, OffsetDateTime handoverFinalNoticeAt) {

        long discountTotal() {
            return discount + platformDiscount + shippingDiscount + coinDiscount;
        }

        boolean cod() {
            return "COD".equals(paymentMethod);
        }
    }

    // ===== 7.1 =====

    @Transactional(readOnly = true)
    public CursorPage<BuyerOrderViews.Summary> list(long userId, StatusGroup group, Long shopId, String cursor,
                                                     Integer limit) {
        int size = limit == null ? DEFAULT_LIMIT : Math.max(1, Math.min(limit, MAX_LIMIT));
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE o.customer_id = ?");
        List<Object> args = new ArrayList<>();
        args.add(userId);
        if (group != null) {
            sql.append(" AND ").append(group.sql);
        }
        if (shopId != null) {
            sql.append(" AND vp.id = ?");
            args.add(shopId);
        }
        if (cursor != null && !cursor.isBlank()) {
            Cursor c = Cursor.decode(cursor.trim());
            sql.append(" AND (o.created_at, o.id) < (?, ?)");
            args.add(c.createdAt());
            args.add(c.id());
        }
        sql.append(" ORDER BY o.created_at DESC, o.id DESC LIMIT ?");
        args.add(size + 1);
        List<Row> rows = jdbc.query(sql.toString(), BuyerOrderQuery::row, args.toArray());
        boolean hasMore = rows.size() > size;
        if (hasMore) {
            rows = rows.subList(0, size);
        }
        Map<Long, List<BuyerOrderViews.Item>> items = items(rows.stream().map(Row::id).toList(), false);
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<BuyerOrderViews.Summary> out = new ArrayList<>(rows.size());
        for (Row r : rows) {
            out.add(summary(r, items.getOrDefault(r.id(), List.of()), now));
        }
        String next = hasMore && !rows.isEmpty()
                ? new Cursor(rows.get(rows.size() - 1).createdAt(), rows.get(rows.size() - 1).id()).encode() : null;
        return new CursorPage<>(out, new CursorPage.Pagination(size, hasMore, next));
    }

    /** {@code summary.counts} — số đơn theo từng nhóm trên toàn bộ đơn của khách (một câu SQL). */
    @Transactional(readOnly = true)
    public Map<String, Long> counts(long userId) {
        StringBuilder sql = new StringBuilder("SELECT ");
        StatusGroup[] groups = StatusGroup.values();
        for (int i = 0; i < groups.length; i++) {
            if (i > 0) {
                sql.append(", ");
            }
            sql.append("COUNT(*) FILTER (WHERE ").append(groups[i].sql).append(") AS ").append(groups[i].name().toLowerCase());
        }
        sql.append(" FROM orders o WHERE o.customer_id = ?");
        return jdbc.queryForObject(sql.toString(), (rs, n) -> {
            Map<String, Long> m = new LinkedHashMap<>();
            for (StatusGroup g : groups) {
                m.put(g.name(), rs.getLong(g.name().toLowerCase()));
            }
            return m;
        }, userId);
    }

    // ===== 7.2 =====

    @Transactional(readOnly = true)
    public BuyerOrderViews.Detail detail(long userId, long orderId) {
        Row r = jdbc.query(SELECT + "WHERE o.id = ? AND o.customer_id = ?", BuyerOrderQuery::row, orderId, userId)
                .stream().findFirst().orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<BuyerOrderViews.Item> items = items(List.of(r.id()), true).getOrDefault(r.id(), List.of());
        BuyerOrderViews.Summary s = summary(r, items, now);
        List<BuyerOrderViews.Event> milestones = OrderMilestones.of(new OrderMilestones.Times(r.createdAt(), r.cod(),
                r.paymentConfirmedAt(), r.confirmedAt(), r.readyForPickupAt(), r.deliveredAt(), r.customerConfirmedAt(),
                r.completedAt(), r.cancelledAt()));
        OffsetDateTime releaseAt = escrow.of(r.id())
                .filter(e -> e.held() || e.pendingFunding())
                .map(OrderEscrowGateway.EscrowView::releaseEligibleAt).orElse(null);
        return new BuyerOrderViews.Detail(s.id(), s.code(), s.checkoutSessionId(), s.status(), s.paymentMethod(), s.shop(),
                s.items(), s.subtotal(), s.shippingFee(), s.discountTotal(), s.grandTotal(), s.paymentExpiresAt(),
                s.deliveredAt(), s.customerConfirmedAt(), s.isReviewed(), s.allowedActions(), r.createdAt(),
                new BuyerOrderViews.Money(r.subTotal(), r.shippingFee(), r.discountTotal(), r.discount(), r.platformDiscount(),
                        r.shippingDiscount(), r.coinDiscount(), r.grandTotal()),
                address(r.addressJson()), shipment(r.id(), milestones), milestones, releaseAt,
                OrderActions.returnWindowClosed(r.deliveredAt(), now), refund(r.id()), r.cancelReason(), r.cancelledBy(),
                r.cancelledAt(), r.buyerNote(), r.completedAt(), r.returnDecisionDueAt(), lostParcel(r.id(), r.cod()),
                handover.view(r.status(), r.shippingExpectedAt(), r.confirmedAt(), r.handoverFinalNoticeAt(), now));
    }

    /** Khoản đòi thất lạc chiều đi mới nhất của đơn (read-model {@code carrier_claims} — L04.05). */
    private BuyerOrderViews.LostParcel lostParcel(long orderId, boolean cod) {
        return jdbc.query("""
                SELECT status, created_at FROM carrier_claims
                WHERE order_id = ? AND kind = 'LOST_OUTBOUND' AND status <> 'DISMISSED' ORDER BY id DESC LIMIT 1""",
                (rs, n) -> new BuyerOrderViews.LostParcel("PENDING_REVIEW".equals(rs.getString(1)) ? "VERIFYING" : "CONFIRMED",
                        rs.getObject(2, OffsetDateTime.class), cod), orderId).stream().findFirst().orElse(null);
    }

    // ===== ghép =====

    private static BuyerOrderViews.Summary summary(Row r, List<BuyerOrderViews.Item> items, OffsetDateTime now) {
        List<String> actions = OrderActions.of(new OrderActions.Facts(r.status(), r.paymentMethod(), r.deliveredAt(),
                r.customerConfirmedAt(), r.reviewed(), r.hasShipment(), r.openRefund(), r.anyRefund()), now);
        OffsetDateTime expires = "PENDING_PAYMENT".equals(r.status()) && !r.cod() ? r.sessionExpiresAt() : null;
        BuyerOrderViews.ShopMini shop = new BuyerOrderViews.ShopMini(r.shopId() == null ? 0 : r.shopId(),
                r.shopName(), r.mall());
        return new BuyerOrderViews.Summary(r.id(), r.code(), r.sessionId(), r.status(), r.paymentMethod(), shop, items,
                r.subTotal(), r.shippingFee(), r.discountTotal(), r.grandTotal(), expires, r.deliveredAt(),
                r.customerConfirmedAt(), r.reviewed(), actions);
    }

    /** Dòng hàng theo đơn, giữ thứ tự id. {@code withPaidPrice}: thêm {@code paid_unit_price} (chi tiết 7.2). */
    private Map<Long, List<BuyerOrderViews.Item>> items(List<Long> orderIds, boolean withPaidPrice) {
        Map<Long, List<BuyerOrderViews.Item>> out = new LinkedHashMap<>();
        if (orderIds.isEmpty()) {
            return out;
        }
        record Line(long id, long orderId, long variantId, String nameSnapshot, String variantName, int quantity,
                    BigDecimal unitPrice, BigDecimal lineTotal, BigDecimal proratedDiscount) {
        }
        List<Line> lines = jdbc.query("""
                SELECT id, order_id, product_variant_id, product_name_snapshot, variant_name_snapshot, quantity, unit_price,
                       line_total, prorated_discount
                FROM order_items WHERE order_id = ANY (CAST(? AS bigint[])) ORDER BY order_id, id""",
                (rs, n) -> new Line(rs.getLong("id"), rs.getLong("order_id"), rs.getLong("product_variant_id"),
                        rs.getString("product_name_snapshot"), rs.getString("variant_name_snapshot"),
                        rs.getInt("quantity"), rs.getBigDecimal("unit_price"), rs.getBigDecimal("line_total"), rs.getBigDecimal("prorated_discount")),
                VariantFacade.pgArray(orderIds.toArray(Long[]::new)));
        Map<Long, VariantFacade.VariantLine> info = variants.lines(lines.stream().map(Line::variantId).distinct().toList());
        for (Line l : lines) {
            VariantFacade.VariantLine v = info.get(l.variantId());
            Long paid = null;
            if (withPaidPrice && l.quantity() > 0) {
                paid = l.lineTotal().subtract(l.proratedDiscount()).max(BigDecimal.ZERO)
                        .divide(BigDecimal.valueOf(l.quantity()), 0, RoundingMode.DOWN).longValue();
            }
            String name = l.nameSnapshot() != null ? l.nameSnapshot() : v == null ? null : v.productName();
            out.computeIfAbsent(l.orderId(), k -> new ArrayList<>()).add(new BuyerOrderViews.Item(l.id(),
                    v == null ? 0 : v.productId(), l.variantId(), v == null ? null : v.productSlug(), name,
                    v == null ? null : v.imageUrl(), l.variantName(), l.quantity(),
                    l.unitPrice().longValue(), paid));
        }
        return out;
    }

    private BuyerOrderViews.Address address(String snapshot) {
        if (snapshot == null) {
            return null;
        }
        try {
            JsonNode n = json.readTree(snapshot);
            return new BuyerOrderViews.Address(text(n, "recipient_name"), text(n, "phone_number"), text(n, "full_address"));
        } catch (Exception e) {
            return null;
        }
    }

    private static String text(JsonNode n, String field) {
        JsonNode v = n.get(field);
        return v == null || v.isNull() ? null : v.asText();
    }

    /** Vận đơn chiều đi mới nhất + sự kiện hãng (mọi lần giao) trộn với mốc của đơn; chưa có vận đơn → {@code null}. */
    private BuyerOrderViews.Shipment shipment(long orderId, List<BuyerOrderViews.Event> milestones) {
        record Tracking(long id, String carrier, String code, OffsetDateTime eta, OffsetDateTime deliveredAt) {
        }
        List<Tracking> t = jdbc.query("""
                SELECT id, carrier_type, tracking_code, estimated_delivery_at, actual_delivered_at FROM shipment_trackings
                WHERE order_id = ? AND direction = 'OUTBOUND' ORDER BY id DESC LIMIT 1""",
                (rs, n) -> new Tracking(rs.getLong("id"), rs.getString("carrier_type"), rs.getString("tracking_code"),
                        rs.getObject("estimated_delivery_at", OffsetDateTime.class),
                        rs.getObject("actual_delivered_at", OffsetDateTime.class)), orderId);
        if (t.isEmpty()) {
            return null;
        }
        Tracking k = t.get(0);
        List<BuyerOrderViews.Event> carrier = jdbc.query("""
                SELECT event_status, description, location, occurred_at FROM shipment_events
                WHERE shipment_id IN (SELECT id FROM shipment_trackings WHERE order_id = ? AND direction = 'OUTBOUND')
                ORDER BY occurred_at DESC, id DESC""",
                (rs, n) -> new BuyerOrderViews.Event(rs.getString("event_status"), BuyerOrderViews.SOURCE_CARRIER,
                        rs.getString("description"), rs.getString("location"),
                        rs.getObject("occurred_at", OffsetDateTime.class)), orderId);
        return new BuyerOrderViews.Shipment(k.carrier(), k.code(), k.eta(), k.deliveredAt(),
                OrderMilestones.merge(carrier, milestones));
    }

    /**
     * Yêu cầu trả hàng mới nhất (7.2 {@code refund_request}): {@code deadline_at} = hạn của bước hiện tại, {@code shop_message}
     * và {@code message_from}, {@code close_reason} theo {@link RefundClosure} (cùng luật {@code RefundQueries} của support).
     */
    private BuyerOrderViews.RefundSummary refund(long orderId) {
        List<BuyerOrderViews.RefundSummary> r = jdbc.query("""
                SELECT id, status, request_type, reason, refund_amount, evidence_request_note, resolution_note,
                       shop_response_due_at, evidence_requested_at, shop_rejected_at, return_due_at, return_shipped_at,
                       refund_bank_masked, resolved_at, resolved_by_staff_id
                FROM refund_requests WHERE order_id = ? ORDER BY id DESC LIMIT 1""", (rs, n) -> {
                    String status = rs.getString("status");
                    OffsetDateTime deadline = switch (status) {
                        case "REQUESTED" -> rs.getObject("shop_response_due_at", OffsetDateTime.class);
                        case "AWAITING_EVIDENCE" -> plus48h(rs.getObject("evidence_requested_at", OffsetDateTime.class));
                        case "SHOP_REJECTED" -> plus48h(rs.getObject("shop_rejected_at", OffsetDateTime.class));
                        case "AWAITING_RETURN_SHIPMENT" -> rs.getObject("return_shipped_at", OffsetDateTime.class) == null
                                ? rs.getObject("return_due_at", OffsetDateTime.class) : null;
                        default -> null;
                    };
                    RefundClosure.CloseReason closed = RefundClosure.reasonOf(status,
                            rs.getObject("resolved_by_staff_id", Long.class),
                            rs.getObject("shop_rejected_at", OffsetDateTime.class),
                            rs.getObject("resolved_at", OffsetDateTime.class));
                    RefundClosure.Message message = RefundClosure.messageOf(status, closed,
                            rs.getString("evidence_request_note"), rs.getString("resolution_note"));
                    long id = rs.getLong("id");
                    return new BuyerOrderViews.RefundSummary(id, "RFN-" + String.format("%04d", id), status,
                            rs.getString("request_type"), rs.getString("reason"),
                            rs.getBigDecimal("refund_amount").longValue(), message.text(), message.fromName(),
                            RefundClosure.name(closed), deadline, rs.getString("refund_bank_masked"),
                            rs.getObject("resolved_at", OffsetDateTime.class));
                }, orderId);
        return r.isEmpty() ? null : r.get(0);
    }

    private static OffsetDateTime plus48h(OffsetDateTime t) {
        return t == null ? null : t.plusHours(48);
    }

    private static Row row(ResultSet rs, int n) throws SQLException {
        return new Row(rs.getLong("id"), rs.getString("order_code"), rs.getObject("checkout_session_id", Long.class),
                rs.getString("status"), rs.getString("payment_method"), rs.getLong("customer_id"), rs.getLong("vendor_id"),
                money(rs, "sub_total"), money(rs, "shipping_fee"), money(rs, "discount_amount"),
                money(rs, "platform_discount_amount"), money(rs, "shipping_discount_amount"),
                money(rs, "coin_discount_amount"), money(rs, "grand_total"),
                rs.getObject("created_at", OffsetDateTime.class), rs.getObject("payment_confirmed_at", OffsetDateTime.class),
                rs.getObject("confirmed_at", OffsetDateTime.class), rs.getObject("ready_for_pickup_at", OffsetDateTime.class),
                rs.getObject("delivered_at", OffsetDateTime.class),
                rs.getObject("customer_confirmed_at", OffsetDateTime.class),
                rs.getObject("completed_at", OffsetDateTime.class), rs.getObject("cancelled_at", OffsetDateTime.class),
                rs.getString("cancelled_by"), rs.getString("cancel_reason"), rs.getString("buyer_note"),
                rs.getBoolean("is_reviewed"), rs.getString("shipping_address_snapshot_json"),
                rs.getObject("session_expires_at", OffsetDateTime.class), rs.getObject("shop_id", Long.class),
                rs.getString("shop_name"), rs.getBoolean("is_mall"), rs.getBoolean("has_shipment"),
                rs.getBoolean("open_refund"), rs.getBoolean("any_refund"),
                rs.getObject("return_decision_due_at", OffsetDateTime.class),
                rs.getObject("shipping_expected_at", OffsetDateTime.class),
                rs.getObject("handover_final_notice_at", OffsetDateTime.class));
    }

    private static long money(ResultSet rs, String column) throws SQLException {
        BigDecimal v = rs.getBigDecimal(column);
        return v == null ? 0 : v.setScale(0, RoundingMode.HALF_UP).longValue();
    }

    /** Con trỏ = Base64URL({@code <created_at ISO>|<id>}); hỏng → 422 trường {@code cursor}. */
    record Cursor(OffsetDateTime createdAt, long id) {

        String encode() {
            String raw = createdAt.toInstant() + "|" + id;
            return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
        }

        static Cursor decode(String value) {
            try {
                String raw = new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
                int sep = raw.indexOf('|');
                return new Cursor(Instant.parse(raw.substring(0, sep)).atOffset(ZoneOffset.UTC),
                        Long.parseLong(raw.substring(sep + 1)));
            } catch (RuntimeException e) {
                throw InvalidRequestException.of("cursor", "INVALID_FORMAT", value, "Con trỏ phân trang không hợp lệ.");
            }
        }
    }
}
