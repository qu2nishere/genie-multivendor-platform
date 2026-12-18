// Sự thật về đơn nằm ở bảng của module khác, đọc bằng SQL (read-model — order không import shipping / support; plan C5 Q15)
package com.genie.order.order.application;

import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Trạng thái yêu cầu trả hàng "đang mở" = chưa kết thúc (UC-ORD-11, 12, UC-SUP-01): {@code REQUESTED, AWAITING_EVIDENCE,
 * SHOP_REJECTED, DISPUTED, AWAITING_RETURN_SHIPMENT, APPROVED}; kết thúc = {@code RETURN_FAILED, REJECTED, REFUNDED}.
 */
@Component
public class OrderReadFacts {

    static final String OPEN_REFUND_STATUSES =
            "('REQUESTED', 'AWAITING_EVIDENCE', 'SHOP_REJECTED', 'DISPUTED', 'AWAITING_RETURN_SHIPMENT', 'APPROVED')";

    private final JdbcTemplate jdbc;

    public OrderReadFacts(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Thông tin tối thiểu để chọn đường hủy — đọc bằng SQL để KHÔNG nạp entity trước khi khóa (tránh bản cũ trong phiên JPA). */
    public record Peek(long customerId, String status, String paymentMethod, Long checkoutSessionId) {
    }

    public Optional<Peek> peek(long orderId) {
        List<Peek> rows = jdbc.query("SELECT customer_id, status, payment_method, checkout_session_id FROM orders WHERE id = ?",
                (rs, n) -> new Peek(rs.getLong("customer_id"), rs.getString("status"), rs.getString("payment_method"),
                        rs.getObject("checkout_session_id", Long.class)), orderId);
        return rows.stream().findFirst();
    }

    /** Số đơn con của một phiên checkout. */
    public int ordersInSession(long sessionId) {
        Integer n = jdbc.queryForObject("SELECT count(*) FROM orders WHERE checkout_session_id = ?", Integer.class, sessionId);
        return n == null ? 0 : n;
    }

    public boolean hasOpenRefund(long orderId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM refund_requests WHERE order_id = ? "
                + "AND status IN " + OPEN_REFUND_STATUSES + ")", Boolean.class, orderId));
    }

    /** Đã có vận đơn chiều đi — đơn đã bàn giao / đang bàn giao cho hãng, không hủy trực tiếp được (UC-ORD-10 b2). */
    public boolean hasOutboundShipment(long orderId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM shipment_trackings WHERE order_id = ? "
                + "AND direction = 'OUTBOUND')", Boolean.class, orderId));
    }
}
