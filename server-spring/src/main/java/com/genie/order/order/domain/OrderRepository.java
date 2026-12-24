package com.genie.order.order.domain;

import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<Order, Long> {

    /** Khóa đơn của đúng shop — đơn shop khác coi như không tồn tại (IDOR — plan C4 N3). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id and o.vendorId = :vendorId")
    Optional<Order> lockForVendor(long id, long vendorId);

    /**
     * Đơn chờ shop xác nhận quá hạn (plan C4 D3): COD {@code PENDING_PAYMENT} tính từ lúc đặt, online {@code PAID} tính từ
     * lúc trả tiền. Chỉ lấy id — {@code AutoConfirmOrdersJob} khóa từng đơn trong transaction riêng.
     */
    @Query(value = """
            SELECT id FROM orders
            WHERE (payment_method = 'COD' AND status = 'PENDING_PAYMENT' AND created_at <= :cutoff)
               OR (payment_method <> 'COD' AND status = 'PAID' AND delivered_at IS NULL AND payment_confirmed_at <= :cutoff)
            ORDER BY id
            LIMIT :limit
            """, nativeQuery = true)
    List<Long> findIdsAwaitingConfirmation(OffsetDateTime cutoff, int limit);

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
              AND ((o.status = 'DELIVERED' AND o.payment_method <> 'COD') OR (o.status = 'PAID' AND o.payment_method = 'COD')
                   OR o.status = 'PARTIALLY_REFUNDED')
              AND NOT EXISTS (SELECT 1 FROM refund_requests r WHERE r.order_id = o.id AND r.status IN
                  ('REQUESTED', 'AWAITING_EVIDENCE', 'SHOP_REJECTED', 'DISPUTED', 'AWAITING_RETURN_SHIPMENT', 'APPROVED'))
            ORDER BY o.delivered_at, o.id LIMIT :limit""", nativeQuery = true)
    List<Long> findIdsDueForAutoComplete(@Param("cutoff") OffsetDateTime cutoff, @Param("limit") int limit);

    /** Id đơn hàng hoàn về shop đã quá hạn xử lý (plan 2026-12-18) — job tự hoàn tiền. Cũ trước. */
    @Query(value = """
            SELECT id FROM orders
            WHERE status = 'RETURNED_AWAITING_ACTION' AND return_decision_due_at <= :now
            ORDER BY return_decision_due_at, id LIMIT :limit""", nativeQuery = true)
    List<Long> findIdsDueForReturnRefund(@Param("now") OffsetDateTime now, @Param("limit") int limit);

    /**
     * Id đơn trễ bàn giao có việc phải làm (policy 10.7): chưa nhắc, tới lúc cảnh báo cuối, hoặc tới lúc tự hủy. Hạn là
     * {@code shipping_expected_at}; đơn xác nhận trước khi có mốc này thì tính từ {@code confirmed_at}. Người gọi khóa và kiểm lại.
     */
    @Query(value = """
            SELECT o.id FROM orders o
            CROSS JOIN LATERAL (SELECT coalesce(o.shipping_expected_at,
                                    o.confirmed_at + make_interval(secs => :windowSeconds)) AS due) h
            WHERE o.status IN ('CONFIRMED', 'PREPARING') AND o.id > :after AND h.due <= :now
              AND (o.handover_reminded_at IS NULL
                   OR (o.handover_final_notice_at IS NULL AND h.due <= :warnBefore)
                   OR (o.handover_final_notice_at <= :noticeBefore AND h.due <= :cancelBefore))
            ORDER BY o.id LIMIT :limit""", nativeQuery = true)
    List<Long> findIdsOverdueHandover(@Param("now") OffsetDateTime now, @Param("windowSeconds") long windowSeconds,
                                      @Param("warnBefore") OffsetDateTime warnBefore,
                                      @Param("cancelBefore") OffsetDateTime cancelBefore,
                                      @Param("noticeBefore") OffsetDateTime noticeBefore, @Param("after") long after,
                                      @Param("limit") int limit);
}
