package com.genie.support;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Dựng đơn / ký quỹ / lượt xem / khiếu nại có số tiền biết trước cho các IT báo cáo (plan C10 Q03.01, D9 — "ReportFixtures
 * dùng chung"). Ghi thẳng CSDL (không đi máy trạng thái) để đặt được mọi mốc thời gian; chỉ dùng cho test đọc báo cáo.
 */
public class ReportFixtures {

    private static final AtomicLong SEQ = new AtomicLong(System.nanoTime() % 1_000_000);

    private final JdbcTemplate jdbc;

    public ReportFixtures(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Một dòng hàng: số lượng × đơn giá, hoa hồng, giảm giá voucher shop của dòng. */
    public record Line(long variantId, int qty, long unitPrice, long commission, long shopDiscount) {
    }

    /**
     * Đơn của shop với mốc ghi nhận {@code recordedAt}: online → {@code payment_confirmed_at} (= {@code recordedAt}) và
     * {@code confirmed_at} sau 1 giờ; COD → {@code confirmed_at} (= {@code recordedAt}). {@code recordedAt = null} → đơn chưa
     * thanh toán / chưa xác nhận. {@code grand_total} = tiền hàng − voucher shop + phí ship.
     */
    public long order(long vendor, long customer, String method, String status, OffsetDateTime recordedAt, long shippingFee,
                      Line... lines) {
        long sub = 0;
        long shop = 0;
        for (Line l : lines) {
            sub += (long) l.qty() * l.unitPrice();
            shop += l.shopDiscount();
        }
        boolean cod = "COD".equals(method);
        Timestamp paid = recordedAt == null || cod ? null : ts(recordedAt);
        Timestamp confirmed = recordedAt == null ? null : ts(cod ? recordedAt : recordedAt.plusHours(1));
        long id = jdbc.queryForObject("""
                INSERT INTO orders (order_code, customer_id, vendor_id, shipping_address_snapshot_json, sub_total, shipping_fee,
                                    discount_amount, grand_total, payment_method, payment_status, funding_status,
                                    payment_confirmed_at, confirmed_at, status, created_at, updated_at)
                VALUES (?, ?, ?, '{}'::jsonb, ?, ?, ?, ?, ?, ?, 'UNFUNDED', ?, ?, ?, ?, ?) RETURNING id""", Long.class,
                "TR-RPT-" + SEQ.incrementAndGet(), customer, vendor, sub, shippingFee, shop, sub - shop + shippingFee, method,
                paid == null ? "PENDING" : "SUCCESS", paid, confirmed, status,
                recordedAt == null ? new Timestamp(System.currentTimeMillis()) : ts(recordedAt.minusMinutes(5)),
                new Timestamp(System.currentTimeMillis()));
        for (Line l : lines) {
            long line = (long) l.qty() * l.unitPrice();
            jdbc.update("""
                    INSERT INTO order_items (order_id, product_variant_id, product_name_snapshot, sku_snapshot, quantity,
                                             unit_price, line_total, shop_discount, gross_amount, commission_rate,
                                             commission_amount, vendor_receivable)
                    VALUES (?, ?, 'Sản phẩm báo cáo', 'SKU', ?, ?, ?, ?, ?, 0.0500, ?, ?)""", id, l.variantId(), l.qty(),
                    l.unitPrice(), line, l.shopDiscount(), line - l.shopDiscount(), l.commission(),
                    line - l.shopDiscount() - l.commission());
        }
        return id;
    }

    /** Đặt một cột thời gian / cờ của đơn (vd {@code delivered_at}, {@code cancelled_by}, {@code auto_confirmed}). */
    public void set(long orderId, String column, Object value) {
        Object v = value instanceof OffsetDateTime t ? ts(t) : value;
        jdbc.update("UPDATE orders SET " + column + " = ? WHERE id = ?", v, orderId);
    }

    public String code(long orderId) {
        return jdbc.queryForObject("SELECT order_code FROM orders WHERE id = ?", String.class, orderId);
    }

    /** Ký quỹ của đơn. */
    public void escrow(long orderId, long vendor, String status, long gross, long commission, long net,
                       OffsetDateTime releasedAt) {
        jdbc.update("""
                INSERT INTO escrow_ledgers (order_id, vendor_id, gross_amount, commission_fee, platform_shipping_fee,
                                            shop_shipping_subsidy, net_amount, status, released_at, created_at)
                VALUES (?, ?, ?, ?, 0, 0, ?, ?, ?, now())""", orderId, vendor, gross, commission, net, status,
                releasedAt == null ? null : ts(releasedAt));
    }

    /** Lượt xem gộp theo ngày / nguồn (cộng dồn nếu đã có). */
    public void views(long productId, long vendor, LocalDate day, String source, int views, int unique) {
        jdbc.update("""
                INSERT INTO product_view_stats (product_id, vendor_id, stat_date, source, view_count, unique_visitor_count,
                                                add_to_cart_count)
                VALUES (?, ?, ?, ?, ?, ?, 0)
                ON CONFLICT (product_id, stat_date, source) DO UPDATE
                   SET view_count = product_view_stats.view_count + EXCLUDED.view_count,
                       unique_visitor_count = product_view_stats.unique_visitor_count + EXCLUDED.unique_visitor_count""",
                productId, vendor, day, source, views, unique);
    }

    /** Yêu cầu trả hàng của đơn ({@code outcome} = phán quyết sàn, có thể {@code null}). */
    public long refund(long orderId, long customer, String status, long amount, OffsetDateTime requestedAt,
                       OffsetDateTime dueAt, String outcome, OffsetDateTime resolvedAt) {
        return jdbc.queryForObject("""
                INSERT INTO refund_requests (order_id, requested_by_user_id, refund_amount, request_type, status, requested_at,
                                             shop_response_due_at, dispute_outcome, resolved_at, updated_at)
                VALUES (?, ?, ?, 'REFUND_ONLY', ?, ?, ?, ?, ?, now()) RETURNING id""", Long.class, orderId, customer, amount,
                status, ts(requestedAt), ts(dueAt), outcome, resolvedAt == null ? null : ts(resolvedAt));
    }

    /** Ví shop (băm số dư giả — báo cáo chỉ đọc). */
    public void wallet(long vendor, long balance, long pendingWithdrawal) {
        jdbc.update("""
                INSERT INTO vendor_wallets (vendor_id, balance, pending_withdrawal, balance_hash, version, created_at, updated_at)
                VALUES (?, ?, ?, 'test', 0, now(), now())
                ON CONFLICT (vendor_id) DO UPDATE SET balance = EXCLUDED.balance,
                    pending_withdrawal = EXCLUDED.pending_withdrawal""", vendor, balance, pendingWithdrawal);
    }

    /** Hội thoại có {@code unread} tin chưa đọc phía shop. */
    public void unreadChat(long vendor, long customer, int unread) {
        jdbc.update("INSERT INTO conversations (customer_id, vendor_id, vendor_unread_count, created_at, updated_at) "
                + "VALUES (?, ?, ?, now(), now())", customer, vendor, unread);
    }

    public static Timestamp ts(OffsetDateTime t) {
        return Timestamp.from(t.toInstant());
    }
}
