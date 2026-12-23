// Read-model SQL của Dashboard sàn — UC-ADM-06 (API_SPEC 11.1 queues, 11.2 bảng định nghĩa; plan C10 N1, D7, D9, Q04.01)
package com.genie.admin.dashboard.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Câu SQL có tên, tham số hóa, JOIN thẳng bảng của order / payment / support / vendor / catalog (admin không import các
 * module đó — vòng {@code payment → vendor → admin}). Tiền làm tròn về số nguyên VND.
 */
@Component
public class AdminDashboardQueries {

    /** Đơn tính GMV sàn (D7): đã giao — gồm COD đã đối soát ({@code PAID} có {@code delivered_at}) và hoàn một phần. */
    static final String GMV_ORDER = " o.delivered_at >= :start AND o.delivered_at < :end "
            + "AND o.status IN ('DELIVERED', 'COMPLETED', 'PAID', 'PARTIALLY_REFUNDED') ";

    private final NamedParameterJdbcTemplate jdbc;

    public AdminDashboardQueries(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** {@code refundAdjustment} — phần sàn tài trợ đảo lại khi hoàn tiền (âm = giảm chi phí), trừ ship sàn hoàn cho khách. */
    public record Costs(long voucher, long coin, long refundAdjustment, long gatewayFee) {
    }

    public record Holdings(long escrowHeld, long walletBalances) {
    }

    public record PendingMoney(long payableWithdrawals, long blockedWithdrawals, long codRemittances, long refundsPending,
                               long openDisputes) {
    }

    public record ShopGmv(long shopId, String name, long gmv) {
    }

    public record ProductSold(long productId, String name, long sold) {
    }

    public record GrowingRow(long shopId, String name, String logo, String categoryName, long sold, double rating,
                             double growthPercent, long gmv) {
    }

    public record OrderLine(String code, String shop, OffsetDateTime deliveredAt, long grandTotal, long commission,
                            long platformDiscount, String escrowStatus) {
    }

    // ---------- tiền ----------

    public long gmv(OffsetDateTime start, OffsetDateTime end) {
        return money(jdbc.queryForObject("SELECT coalesce(sum(o.grand_total), 0) FROM orders o WHERE" + GMV_ORDER,
                period(start, end), BigDecimal.class));
    }

    public long commission(OffsetDateTime start, OffsetDateTime end) {
        return money(jdbc.queryForObject("""
                SELECT coalesce(sum(commission_fee), 0) FROM escrow_ledgers
                WHERE status = 'RELEASED' AND released_at >= :start AND released_at < :end""", period(start, end),
                BigDecimal.class));
    }

    /** Chi phí sàn tài trợ + phí cổng đọc sổ cái (Nợ − Có — bút toán đảo khi hoàn tự trừ). */
    public Costs costs(OffsetDateTime start, OffsetDateTime end) {
        return jdbc.queryForObject("""
                SELECT coalesce(sum(debit - credit) FILTER (WHERE account = 'MARKETING_EXPENSE'
                                AND event_type IN ('PLATFORM_VOUCHER', 'FREESHIP_COST')), 0) AS voucher,
                       coalesce(sum(debit - credit) FILTER (WHERE account = 'MARKETING_EXPENSE'
                                AND event_type = 'COIN_COST'), 0) AS coin,
                       coalesce(sum(debit - credit) FILTER (WHERE account = 'MARKETING_EXPENSE'
                                AND event_type = 'REFUND'), 0) AS refund,
                       coalesce(sum(debit - credit) FILTER (WHERE account = 'GATEWAY_FEE_EXPENSE'), 0) AS gateway
                FROM financial_ledger WHERE created_at >= :start AND created_at < :end""", period(start, end),
                (rs, n) -> new Costs(money(rs.getBigDecimal("voucher")), money(rs.getBigDecimal("coin")),
                        money(rs.getBigDecimal("refund")), money(rs.getBigDecimal("gateway"))));
    }

    public Holdings holdings() {
        return jdbc.queryForObject("""
                SELECT (SELECT coalesce(sum(gross_amount), 0) FROM escrow_ledgers
                        WHERE status IN ('HELD', 'DISPUTED', 'FROZEN')) AS escrow,
                       (SELECT coalesce(sum(balance), 0) FROM vendor_wallets) AS wallets""", new MapSqlParameterSource(),
                (rs, n) -> new Holdings(money(rs.getBigDecimal("escrow")), money(rs.getBigDecimal("wallets"))));
    }

    public PendingMoney pendingMoney() {
        return jdbc.queryForObject("""
                SELECT (SELECT coalesce(sum(wr.amount) FILTER (WHERE vp.kyc_status = 'VERIFIED'), 0)
                        FROM withdrawal_requests wr JOIN vendor_wallets w ON w.id = wr.wallet_id
                        LEFT JOIN vendor_profiles vp ON vp.user_id = w.vendor_id
                        WHERE wr.status IN ('PENDING', 'APPROVED', 'PROCESSING')) AS payable,
                       (SELECT coalesce(sum(wr.amount) FILTER (WHERE vp.kyc_status IS DISTINCT FROM 'VERIFIED'), 0)
                        FROM withdrawal_requests wr JOIN vendor_wallets w ON w.id = wr.wallet_id
                        LEFT JOIN vendor_profiles vp ON vp.user_id = w.vendor_id
                        WHERE wr.status IN ('PENDING', 'APPROVED', 'PROCESSING')) AS blocked,
                       (SELECT coalesce(sum(received_amount), 0) FROM cod_remittances WHERE status = 'WAITING') AS cod,
                       (SELECT coalesce(sum(refund_amount), 0) FROM refund_requests WHERE status = 'APPROVED') AS refunds,
                       (SELECT count(*) FROM refund_requests WHERE status = 'DISPUTED') AS disputes""",
                new MapSqlParameterSource(), (rs, n) -> new PendingMoney(money(rs.getBigDecimal("payable")),
                        money(rs.getBigDecimal("blocked")), money(rs.getBigDecimal("cod")),
                        money(rs.getBigDecimal("refunds")), rs.getLong("disputes")));
    }

    public List<ShopGmv> topShops(OffsetDateTime start, OffsetDateTime end, int limit) {
        return jdbc.query("""
                SELECT vp.id, vp.shop_name, sum(o.grand_total) AS gmv FROM orders o
                JOIN vendor_profiles vp ON vp.user_id = o.vendor_id
                WHERE""" + GMV_ORDER + """
                GROUP BY vp.id, vp.shop_name ORDER BY gmv DESC, vp.id LIMIT :limit""",
                period(start, end).addValue("limit", limit),
                (rs, n) -> new ShopGmv(rs.getLong("id"), rs.getString("shop_name"), money(rs.getBigDecimal("gmv"))));
    }

    /** Tháng của đơn đầu tiên (giờ VN); chưa có đơn → {@code null}. */
    public LocalDate firstOrderDay() {
        return jdbc.queryForObject("SELECT (min(created_at) AT TIME ZONE 'Asia/Ho_Chi_Minh')::date FROM orders",
                new MapSqlParameterSource(), LocalDate.class);
    }

    /** GMV theo {@code day} / {@code week} (thứ Hai) / {@code month}; nhãn {@code YYYY-MM-DD} hoặc {@code YYYY-MM}. */
    public Map<String, Long> gmvSeries(OffsetDateTime start, OffsetDateTime end, String unit) {
        String fmt = "month".equals(unit) ? "YYYY-MM" : "YYYY-MM-DD";
        Map<String, Long> out = new LinkedHashMap<>();
        jdbc.query("SELECT to_char(date_trunc('" + unit + "', o.delivered_at AT TIME ZONE 'Asia/Ho_Chi_Minh'), '" + fmt
                + "') AS label, sum(o.grand_total) AS gmv FROM orders o WHERE" + GMV_ORDER + "GROUP BY 1",
                period(start, end), rs -> {
                    out.put(rs.getString("label"), money(rs.getBigDecimal("gmv")));
                });
        return out;
    }

    // ---------- vận hành ----------

    /** Đơn đang chạy theo nhóm (hiện tại) — đủ 5 nhóm. */
    public Map<String, Long> ordersInProgress() {
        Map<String, Long> out = new LinkedHashMap<>();
        for (String g : List.of("AWAITING_PAYMENT", "PAID", "PREPARING", "DELIVERING", "DELIVERED")) {
            out.put(g, 0L);
        }
        jdbc.query("""
                SELECT CASE WHEN status = 'PENDING_PAYMENT' THEN 'AWAITING_PAYMENT'
                            WHEN status = 'PAID' THEN 'PAID'
                            WHEN status IN ('CONFIRMED', 'PREPARING', 'READY_FOR_PICKUP') THEN 'PREPARING'
                            WHEN status IN ('DELIVERING', 'DELIVERY_FAILED', 'RETURNING', 'RETURNED_AWAITING_ACTION') THEN 'DELIVERING'
                            ELSE 'DELIVERED' END AS grp, count(*) AS n
                FROM orders
                WHERE status IN ('PENDING_PAYMENT', 'CONFIRMED', 'PREPARING', 'READY_FOR_PICKUP', 'DELIVERING',
                                 'DELIVERY_FAILED', 'RETURNING', 'RETURNED_AWAITING_ACTION', 'DELIVERED')
                   OR (status = 'PAID' AND delivered_at IS NULL)
                GROUP BY 1""", new MapSqlParameterSource(), rs -> {
                    out.put(rs.getString("grp"), rs.getLong("n"));
                });
        return out;
    }

    /** Đơn kết thúc trong kỳ: hoàn tất, hủy, trả hàng / hoàn tiền. */
    public Map<String, Long> ordersFinished(OffsetDateTime start, OffsetDateTime end) {
        return jdbc.queryForObject("""
                SELECT (SELECT count(*) FROM orders WHERE status = 'COMPLETED' AND completed_at >= :start AND completed_at < :end) AS completed,
                       (SELECT count(*) FROM orders WHERE status IN ('CANCELLED', 'CANCELLED_BY_VENDOR', 'AUTO_CANCELLED')
                          AND cancelled_at >= :start AND cancelled_at < :end) AS cancelled,
                       (SELECT count(*) FROM refund_requests WHERE status = 'REFUNDED'
                          AND coalesce(resolved_at, updated_at) >= :start AND coalesce(resolved_at, updated_at) < :end) AS refunded
                """, period(start, end), (rs, n) -> {
                    Map<String, Long> m = new LinkedHashMap<>();
                    m.put("COMPLETED", rs.getLong("completed"));
                    m.put("CANCELLED", rs.getLong("cancelled"));
                    m.put("RETURNED_REFUNDED", rs.getLong("refunded"));
                    return m;
                });
    }

    public List<ProductSold> topProducts(OffsetDateTime start, OffsetDateTime end, int limit) {
        return jdbc.query("""
                SELECT pv.product_id, coalesce(max(p.name), max(oi.product_name_snapshot)) AS name, sum(oi.quantity) AS sold
                FROM orders o JOIN order_items oi ON oi.order_id = o.id
                JOIN product_variants pv ON pv.id = oi.product_variant_id
                LEFT JOIN products p ON p.id = pv.product_id
                WHERE""" + GMV_ORDER + """
                GROUP BY pv.product_id ORDER BY sold DESC, pv.product_id LIMIT :limit""",
                period(start, end).addValue("limit", limit),
                (rs, n) -> new ProductSold(rs.getLong("product_id"), rs.getString("name"), rs.getLong("sold")));
    }

    /** Shop tăng trưởng: GMV kỳ {@code [start, end)} so kỳ {@code [prevStart, start)}; chỉ shop có GMV > 0. */
    public List<GrowingRow> growingShops(OffsetDateTime prevStart, OffsetDateTime start, OffsetDateTime end, Long categoryId,
                                         String q, int limit, int offset) {
        return jdbc.query(GROWING + " ORDER BY growth DESC, cur.gmv DESC, vp.id LIMIT :limit OFFSET :offset",
                growingParams(prevStart, start, end, categoryId, q).addValue("limit", limit).addValue("offset", offset),
                (rs, n) -> new GrowingRow(rs.getLong("id"), rs.getString("shop_name"), rs.getString("logo_url"),
                        rs.getString("category_name"), rs.getLong("sold"), rs.getDouble("rating_avg"),
                        rs.getBigDecimal("growth").setScale(1, RoundingMode.HALF_UP).doubleValue(),
                        money(rs.getBigDecimal("gmv"))));
    }

    public long countGrowingShops(OffsetDateTime prevStart, OffsetDateTime start, OffsetDateTime end, Long categoryId,
                                  String q) {
        return jdbc.queryForObject("SELECT count(*) FROM (" + GROWING + ") x",
                growingParams(prevStart, start, end, categoryId, q), Long.class);
    }

    private static final String GROWING = """
            WITH RECURSIVE cats AS (
                SELECT id FROM categories WHERE id = :cat
                UNION ALL SELECT c.id FROM categories c JOIN cats ON c.parent_id = cats.id
            ), cur AS (
                SELECT o.vendor_id, sum(o.grand_total) AS gmv FROM orders o WHERE""" + GMV_ORDER + """
                GROUP BY o.vendor_id
            ), prev AS (
                SELECT o.vendor_id, sum(o.grand_total) AS gmv FROM orders o
                WHERE o.delivered_at >= :prevStart AND o.delivered_at < :start
                  AND o.status IN ('DELIVERED', 'COMPLETED', 'PAID', 'PARTIALLY_REFUNDED')
                GROUP BY o.vendor_id
            ), sold AS (
                SELECT o.vendor_id, sum(oi.quantity) AS n FROM orders o JOIN order_items oi ON oi.order_id = o.id
                WHERE""" + GMV_ORDER + """
                GROUP BY o.vendor_id
            )
            SELECT vp.id, vp.shop_name, vp.logo_url, c.name AS category_name, vp.rating_avg, coalesce(sold.n, 0) AS sold,
                   cur.gmv,
                   CASE WHEN coalesce(prev.gmv, 0) = 0 THEN 100
                        ELSE (cur.gmv - prev.gmv) * 100 / prev.gmv END AS growth
            FROM cur JOIN vendor_profiles vp ON vp.user_id = cur.vendor_id
            LEFT JOIN categories c ON c.id = vp.category_id
            LEFT JOIN prev ON prev.vendor_id = cur.vendor_id
            LEFT JOIN sold ON sold.vendor_id = cur.vendor_id
            WHERE cur.gmv > 0
              AND (CAST(:cat AS BIGINT) IS NULL OR vp.category_id IN (SELECT id FROM cats))
              AND (:q = '' OR position(immutable_unaccent(lower(:q)) IN immutable_unaccent(lower(vp.shop_name))) > 0)""";

    private static MapSqlParameterSource growingParams(OffsetDateTime prevStart, OffsetDateTime start, OffsetDateTime end,
                                                       Long categoryId, String q) {
        return period(start, end).addValue("prevStart", Timestamp.from(prevStart.toInstant()))
                .addValue("cat", categoryId, java.sql.Types.BIGINT).addValue("q", q == null ? "" : q.trim());
    }

    // ---------- hàng chờ (11.1) ----------

    public record Queues(long kycPending, long productsPending, long disputesOpen, long withdrawalsPending,
                         long withdrawalsBlocked, long codRemittancesWaiting, long carrierClaimsPending) {
    }

    public Queues queues() {
        return jdbc.queryForObject("""
                SELECT (SELECT count(*) FROM vendor_profiles WHERE kyc_status IN ('PENDING', 'AI_PROCESSING', 'MANUAL_REVIEW')) AS kyc,
                       (SELECT count(*) FROM products WHERE status = 'PENDING_APPROVAL') AS products,
                       (SELECT count(*) FROM refund_requests WHERE status = 'DISPUTED') AS disputes,
                       (SELECT count(*) FILTER (WHERE vp.kyc_status = 'VERIFIED') FROM withdrawal_requests wr
                          JOIN vendor_wallets w ON w.id = wr.wallet_id LEFT JOIN vendor_profiles vp ON vp.user_id = w.vendor_id
                          WHERE wr.status = 'PENDING') AS wd,
                       (SELECT count(*) FILTER (WHERE vp.kyc_status IS DISTINCT FROM 'VERIFIED') FROM withdrawal_requests wr
                          JOIN vendor_wallets w ON w.id = wr.wallet_id LEFT JOIN vendor_profiles vp ON vp.user_id = w.vendor_id
                          WHERE wr.status = 'PENDING') AS wd_blocked,
                       (SELECT count(*) FROM cod_remittances WHERE status = 'WAITING') AS cod,
                       (SELECT count(*) FROM carrier_claims WHERE status = 'PENDING_REVIEW') AS claims""",
                new MapSqlParameterSource(), (rs, n) -> new Queues(rs.getLong("kyc"), rs.getLong("products"),
                        rs.getLong("disputes"), rs.getLong("wd"), rs.getLong("wd_blocked"), rs.getLong("cod"),
                        rs.getLong("claims")));
    }

    // ---------- CSV chi tiết đơn ----------

    /** Đơn đã giao trong kỳ (đối soát — UC-ADM-06 b4), cũ trước; gọi {@code sink} từng dòng. */
    public void deliveredOrders(OffsetDateTime start, OffsetDateTime end, Consumer<OrderLine> sink) {
        jdbc.query("""
                SELECT o.order_code, vp.shop_name, o.delivered_at, o.grand_total, coalesce(e.commission_fee, 0) AS commission,
                       o.platform_discount_amount,
                       -- COD đóng trước khi thu tiền: CSDL ghi REFUNDED dù không hoàn gì — nhãn riêng (plan sửa sổ cái L08.03)
                       CASE WHEN e.status = 'REFUNDED' AND e.gateway_funded_amount = 0 AND e.cod_funded_amount = 0 THEN 'CLOSED_UNFUNDED' ELSE e.status END AS escrow_status
                FROM orders o LEFT JOIN vendor_profiles vp ON vp.user_id = o.vendor_id
                LEFT JOIN escrow_ledgers e ON e.order_id = o.id
                WHERE""" + GMV_ORDER + " ORDER BY o.delivered_at, o.id", period(start, end), rs -> {
                    sink.accept(new OrderLine(rs.getString("order_code"), rs.getString("shop_name"),
                            rs.getObject("delivered_at", OffsetDateTime.class), money(rs.getBigDecimal("grand_total")),
                            money(rs.getBigDecimal("commission")), money(rs.getBigDecimal("platform_discount_amount")),
                            rs.getString("escrow_status")));
                });
    }

    // ---------- tiện ích ----------

    static MapSqlParameterSource period(OffsetDateTime start, OffsetDateTime end) {
        return new MapSqlParameterSource("start", Timestamp.from(start.toInstant()))
                .addValue("end", Timestamp.from(end.toInstant()));
    }

    static long money(BigDecimal x) {
        return x == null ? 0 : x.setScale(0, RoundingMode.HALF_UP).longValue();
    }
}
