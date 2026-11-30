package com.genie.order.order.domain;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<Order, Long> {

    List<Order> findByCheckoutSessionIdOrderByIdAsc(Long checkoutSessionId);

    /** Khóa dòng đơn trước mọi thay đổi trạng thái của người mua (UC-ORD-10, 11; plan C5 Q16) — chờ nếu luồng khác giữ. */
    @Query(value = "SELECT * FROM orders WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<Order> lockById(@Param("id") long id);

    /** Khóa đơn cho cron tự hoàn tất; đang bị luồng khác giữ (khách vừa bấm "Đã nhận") → rỗng, để lượt sau (UC-ORD-12). */
    @Query(value = "SELECT * FROM orders WHERE id = :id FOR UPDATE SKIP LOCKED", nativeQuery = true)
    Optional<Order> lockIfFree(@Param("id") long id);

    /**
     * Id đơn tới hạn tự hoàn tất (UC-ORD-12; plan C5 Q13): online {@code DELIVERED} hoặc COD {@code PAID} (đã đối soát) đã giao
     * trước {@code cutoff}, ký quỹ {@code HELD}, không có yêu cầu trả hàng đang mở. Đọc bảng của payment / support bằng SQL
     * (read-model — order không import hai module đó). Cũ trước.
     */
    @Query(value = """
            SELECT o.id FROM orders o
            JOIN escrow_ledgers e ON e.order_id = o.id AND e.status = 'HELD'
            WHERE o.delivered_at IS NOT NULL AND o.delivered_at <= :cutoff
              AND ((o.status = 'DELIVERED' AND o.payment_method <> 'COD') OR (o.status = 'PAID' AND o.payment_method = 'COD'))
              AND NOT EXISTS (SELECT 1 FROM refund_requests r WHERE r.order_id = o.id AND r.status IN
                  ('REQUESTED', 'AWAITING_EVIDENCE', 'SHOP_REJECTED', 'DISPUTED', 'AWAITING_RETURN_SHIPMENT', 'APPROVED'))
            ORDER BY o.delivered_at, o.id LIMIT :limit""", nativeQuery = true)
    List<Long> findIdsDueForAutoComplete(@Param("cutoff") OffsetDateTime cutoff, @Param("limit") int limit);
}
