// Read-model SQL của báo cáo shop — UC-VND-08 (API_SPEC 10.2, 10.9 bảng định nghĩa; plan C10 N1, D5, D6, D9, Q03.02)
package com.genie.vendor.analytics.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Mỗi câu một tên, tham số hóa, JOIN thẳng bảng của order / payment / support / catalog (read-model — vendor không import các
 * module đó: vòng phụ thuộc). Mọi số tiền làm tròn về số nguyên VND. Tham số {@code :v} = {@code users.id} của chủ shop.
 */
@Component
public class SellerReportQueries {

    /** Mốc "ghi nhận" của đơn (D9): online → lúc thanh toán thành công; COD → lúc shop xác nhận. */
    static final String RECORDED_AT =
            "(CASE WHEN o.payment_method = 'COD' THEN o.confirmed_at ELSE o.payment_confirmed_at END)";
    static final String IN_PERIOD = " o.vendor_id = :v AND " + RECORDED_AT + " >= :start AND " + RECORDED_AT + " < :end";

    /** Nhóm kết quả đơn (API 10.9 {@code outcomes}). */
    static final String OUTCOME = """
            CASE WHEN o.status IN ('COMPLETED', 'DELIVERED') OR (o.status = 'PAID' AND o.delivered_at IS NOT NULL) THEN 'COMPLETED'
                 WHEN o.status = 'CANCELLED_BY_VENDOR' OR (o.status IN ('CANCELLED', 'AUTO_CANCELLED') AND o.cancelled_by = 'VENDOR')
                      THEN 'REJECTED_BY_SHOP'
                 WHEN o.status IN ('CANCELLED', 'AUTO_CANCELLED') THEN 'CANCELLED_BY_CUSTOMER'
                 WHEN o.status IN ('REFUNDED', 'PARTIALLY_REFUNDED', 'RETURN_REQUESTED', 'RETURN_APPROVED') THEN 'REFUNDED'
                 ELSE 'IN_PROGRESS' END""";

    public static final List<String> OUTCOMES =
            List.of("COMPLETED", "CANCELLED_BY_CUSTOMER", "REJECTED_BY_SHOP", "REFUNDED", "IN_PROGRESS");

    /** Nguồn CSDL → nguồn hiển thị (D6). */
    static final String SOURCE = """
            CASE s.source WHEN 'SEARCH' THEN 'SEARCH' WHEN 'PROMOTION' THEN 'PROMOTION'
                          WHEN 'EXTERNAL_LINK' THEN 'EXTERNAL' ELSE 'HOME' END""";

    public static final List<String> SOURCES = List.of("SEARCH", "HOME", "PROMOTION", "EXTERNAL");

    private final NamedParameterJdbcTemplate jdbc;
    private final Duration handoverWindow;

    public SellerReportQueries(NamedParameterJdbcTemplate jdbc,
                               @Value("${genie.order.handover-window:PT48H}") Duration handoverWindow) {
        this.jdbc = jdbc;
        this.handoverWindow = handoverWindow;
    }

    public record Totals(long orders, long gross, long commission, long shopVoucher) {
    }

    public record Visits(long views, long uniqueVisitors) {
    }

    public record SourceRow(String source, long views) {
    }

    public record ProductRow(long productId, String name, String imageKey, long sold, long revenue, long orders,
                             long uniqueVisitors) {
    }

    public record WorkQueue(long toConfirm, long toPrepare, long overdue, long deliveryFailed, long returnRequests,
                            OffsetDateTime nearestReturnDeadline, long unreadChats) {
    }

    public record Money(long available, long held, long pendingWithdrawal, long codPending) {
    }

    // ---------- Đơn của kỳ ----------

    /** Số đơn, doanh thu gộp, hoa hồng, voucher shop của kỳ. */
    public Totals totals(long v, OffsetDateTime start, OffsetDateTime end) {
        return jdbc.queryForObject("""
                SELECT count(*) AS n, coalesce(sum(o.sub_total), 0) AS gross,
                       coalesce(sum(i.commission), 0) AS commission, coalesce(sum(i.shop_discount), 0) AS shop_voucher
                FROM orders o
                LEFT JOIN LATERAL (SELECT sum(commission_amount) AS commission, sum(shop_discount) AS shop_discount
                                   FROM order_items WHERE order_id = o.id) i ON TRUE
                WHERE """ + IN_PERIOD, period(v, start, end), (rs, n) -> new Totals(rs.getLong("n"),
                money(rs.getBigDecimal("gross")), money(rs.getBigDecimal("commission")),
                money(rs.getBigDecimal("shop_voucher"))));
    }

    /**
     * Doanh thu gộp theo mốc — {@code unit} ∈ {@code hour}, {@code day}, {@code month}; nhãn {@code HH24:00},
     * {@code YYYY-MM-DD}, {@code YYYY-MM} theo giờ VN. Mốc không có đơn không xuất hiện (service điền 0).
     */
    public Map<String, Long> grossSeries(long v, OffsetDateTime start, OffsetDateTime end, String unit) {
        String fmt = switch (unit) {
            case "hour" -> "HH24:00";
            case "month" -> "YYYY-MM";
            default -> "YYYY-MM-DD";
        };
        Map<String, Long> out = new LinkedHashMap<>();
        jdbc.query("SELECT to_char(date_trunc('" + unit + "', " + RECORDED_AT + " AT TIME ZONE 'Asia/Ho_Chi_Minh'), '"
                + fmt + "') AS label, sum(o.sub_total) AS gross FROM orders o WHERE " + IN_PERIOD + " GROUP BY 1",
                period(v, start, end), rs -> {
                    out.merge(rs.getString("label"), money(rs.getBigDecimal("gross")), Long::sum);
                });
        return out;
    }

    /** Kết quả đơn của kỳ — đủ 5 nhóm (thiếu = 0). */
    public Map<String, Long> outcomes(long v, OffsetDateTime start, OffsetDateTime end) {
        Map<String, Long> out = new LinkedHashMap<>();
        OUTCOMES.forEach(k -> out.put(k, 0L));
        jdbc.query("SELECT " + OUTCOME + " AS outcome, count(*) AS n FROM orders o WHERE " + IN_PERIOD + " GROUP BY 1",
                period(v, start, end), rs -> {
                    out.put(rs.getString("outcome"), rs.getLong("n"));
                });
        return out;
    }

    // ---------- Sức khỏe 30 ngày ----------

    /** Khiếu nại sàn phán có lợi cho khách ({@code CARRIER_FAULT} là lỗi hãng — không tính). */
    public long lostDisputes(long v, OffsetDateTime start, OffsetDateTime end) {
        return jdbc.queryForObject("""
                SELECT count(*) FROM refund_requests r JOIN orders o ON o.id = r.order_id
                WHERE o.vendor_id = :v AND r.dispute_outcome IN ('REFUND_NOW', 'RETURN_THEN_REFUND')
                  AND r.resolved_at >= :start AND r.resolved_at < :end""", period(v, start, end), Long.class);
    }

    /** Đơn quá 24 giờ sàn tự xác nhận (UC-LOG-16). */
    public long autoConfirmed(long v, OffsetDateTime start, OffsetDateTime end) {
        return jdbc.queryForObject("""
                SELECT count(*) FROM orders o WHERE o.vendor_id = :v AND o.auto_confirmed
                  AND o.confirmed_at >= :start AND o.confirmed_at < :end""", period(v, start, end), Long.class);
    }

    // ---------- Lượt truy cập ----------

    public Visits visits(long v, java.time.LocalDate from, java.time.LocalDate to) {
        return jdbc.queryForObject("""
                SELECT coalesce(sum(view_count), 0) AS views, coalesce(sum(unique_visitor_count), 0) AS uniq
                FROM product_view_stats WHERE vendor_id = :v AND stat_date BETWEEN :from AND :to""",
                days(v, from, to), (rs, n) -> new Visits(rs.getLong("views"), rs.getLong("uniq")));
    }

    public List<SourceRow> visitsBySource(long v, java.time.LocalDate from, java.time.LocalDate to) {
        return jdbc.query("SELECT " + SOURCE + " AS source, sum(s.view_count) AS views FROM product_view_stats s "
                + "WHERE s.vendor_id = :v AND s.stat_date BETWEEN :from AND :to GROUP BY 1", days(v, from, to),
                (rs, n) -> new SourceRow(rs.getString("source"), rs.getLong("views")));
    }

    // ---------- Sản phẩm bán chạy ----------

    /** Gộp dòng hàng của đơn của kỳ theo sản phẩm, doanh thu giảm dần. */
    public List<ProductRow> topProducts(long v, OffsetDateTime start, OffsetDateTime end, java.time.LocalDate from,
                                        java.time.LocalDate to, int limit) {
        MapSqlParameterSource p = period(v, start, end).addValue("from", from).addValue("to", to).addValue("limit", limit);
        return jdbc.query("""
                WITH lines AS (
                    SELECT pv.product_id, oi.quantity, oi.line_total, oi.order_id, oi.product_name_snapshot
                    FROM orders o JOIN order_items oi ON oi.order_id = o.id
                    JOIN product_variants pv ON pv.id = oi.product_variant_id
                    WHERE """ + IN_PERIOD + """
                ), agg AS (
                    SELECT product_id, sum(quantity) AS sold, sum(line_total) AS revenue, count(DISTINCT order_id) AS orders,
                           max(product_name_snapshot) AS snapshot_name
                    FROM lines GROUP BY product_id
                )
                SELECT a.product_id, coalesce(p.name, a.snapshot_name) AS name, a.sold, a.revenue, a.orders,
                       (SELECT pi.image_url FROM product_images pi WHERE pi.product_id = a.product_id
                        ORDER BY pi.is_primary DESC NULLS LAST, pi.display_order, pi.id LIMIT 1) AS image_key,
                       coalesce((SELECT sum(s.unique_visitor_count) FROM product_view_stats s
                                 WHERE s.product_id = a.product_id AND s.stat_date BETWEEN :from AND :to), 0) AS uniq
                FROM agg a LEFT JOIN products p ON p.id = a.product_id
                ORDER BY a.revenue DESC, a.sold DESC, a.product_id LIMIT :limit""", p,
                (rs, n) -> new ProductRow(rs.getLong("product_id"), rs.getString("name"), rs.getString("image_key"),
                        rs.getLong("sold"), money(rs.getBigDecimal("revenue")), rs.getLong("orders"), rs.getLong("uniq")));
    }

    // ---------- Tổng quan Seller Center (10.2) ----------

    private static final String TO_CONFIRM = """
            SELECT count(*) FROM orders o WHERE o.vendor_id = :v AND ((o.status = 'PENDING_PAYMENT' AND o.payment_method = 'COD')
                       OR (o.status = 'PAID' AND o.delivered_at IS NULL))""";

    /** Đơn chờ shop xác nhận — cùng con số với "Việc cần làm" (badge mục Đơn hàng). */
    public long ordersToConfirm(long v) {
        return jdbc.queryForObject(TO_CONFIRM, new MapSqlParameterSource("v", v), Long.class);
    }

    /** {@code overdue}: đơn quá hạn bàn giao (policy 10.7) — cùng luật với nhãn "Trễ bàn giao" ở danh sách đơn. */
    public WorkQueue workQueue(long v, OffsetDateTime now) {
        MapSqlParameterSource p = new MapSqlParameterSource("v", v).addValue("now", now)
                .addValue("window", handoverWindow.toSeconds());
        return jdbc.queryForObject("""
                SELECT
                  (""" + TO_CONFIRM + """
                  ) AS to_confirm,
                  (SELECT count(*) FROM orders o WHERE o.vendor_id = :v AND o.status IN ('CONFIRMED', 'PREPARING')) AS to_prepare,
                  (SELECT count(*) FROM orders o WHERE o.vendor_id = :v AND o.status IN ('CONFIRMED', 'PREPARING')
                    AND coalesce(o.shipping_expected_at, o.confirmed_at + make_interval(secs => :window)) <= :now) AS overdue,
                  (SELECT count(*) FROM orders o WHERE o.vendor_id = :v AND o.status = 'DELIVERY_FAILED') AS delivery_failed,
                  (SELECT count(*) FROM refund_requests r JOIN orders o ON o.id = r.order_id
                    WHERE o.vendor_id = :v AND r.status = 'REQUESTED') AS returns,
                  (SELECT min(r.shop_response_due_at) FROM refund_requests r JOIN orders o ON o.id = r.order_id
                    WHERE o.vendor_id = :v AND r.status = 'REQUESTED') AS nearest,
                  (SELECT coalesce(sum(c.vendor_unread_count), 0) FROM conversations c WHERE c.vendor_id = :v) AS unread
                """, p, (rs, n) -> new WorkQueue(rs.getLong("to_confirm"), rs.getLong("to_prepare"),
                rs.getLong("overdue"),
                rs.getLong("delivery_failed"), rs.getLong("returns"), rs.getObject("nearest", OffsetDateTime.class),
                rs.getLong("unread")));
    }

    /** Cùng công thức khối tổng quan ví (C9 D1). Shop chưa có ví → 0. */
    public Money money(long v) {
        return jdbc.queryForObject("""
                SELECT coalesce((SELECT balance - pending_withdrawal FROM vendor_wallets WHERE vendor_id = :v), 0) AS available,
                       coalesce((SELECT pending_withdrawal FROM vendor_wallets WHERE vendor_id = :v), 0) AS pending,
                       coalesce((SELECT sum(net_amount) FROM escrow_ledgers
                                 WHERE vendor_id = :v AND status IN ('HELD', 'DISPUTED', 'FROZEN')), 0) AS held,
                       coalesce((SELECT sum(e.net_amount) FROM escrow_ledgers e JOIN orders o ON o.id = e.order_id
                                 WHERE e.vendor_id = :v AND e.status = 'PENDING_FUNDING' AND o.payment_method = 'COD'
                                   AND o.status NOT IN ('CANCELLED', 'CANCELLED_BY_VENDOR', 'AUTO_CANCELLED')), 0) AS cod
                """, new MapSqlParameterSource("v", v), (rs, n) -> new Money(money(rs.getBigDecimal("available")),
                money(rs.getBigDecimal("held")), money(rs.getBigDecimal("pending")), money(rs.getBigDecimal("cod"))));
    }

    /** Số sản phẩm theo 4 trạng thái màn Tổng quan (đủ khóa). */
    public Map<String, Long> productCounts(long v) {
        Map<String, Long> out = new LinkedHashMap<>();
        for (String s : List.of("PUBLISHED", "PENDING_APPROVAL", "DRAFT", "REJECTED")) {
            out.put(s, 0L);
        }
        jdbc.query("SELECT status, count(*) AS n FROM products WHERE vendor_id = :v AND status IN "
                + "('PUBLISHED', 'PENDING_APPROVAL', 'DRAFT', 'REJECTED') GROUP BY status",
                new MapSqlParameterSource("v", v), rs -> {
                    out.put(rs.getString("status"), rs.getLong("n"));
                });
        return out;
    }

    // ---------- tiện ích ----------

    static MapSqlParameterSource period(long v, OffsetDateTime start, OffsetDateTime end) {
        return new MapSqlParameterSource("v", v).addValue("start", Timestamp.from(start.toInstant()))
                .addValue("end", Timestamp.from(end.toInstant()));
    }

    static MapSqlParameterSource days(long v, java.time.LocalDate from, java.time.LocalDate to) {
        return new MapSqlParameterSource("v", v).addValue("from", from).addValue("to", to);
    }

    static long money(BigDecimal x) {
        return x == null ? 0 : x.setScale(0, RoundingMode.HALF_UP).longValue();
    }
}
