package com.genie.order.order.domain;

import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface OrderRepository extends JpaRepository<Order, Long> {

    /** Khóa đơn của đúng shop — đơn shop khác coi như không tồn tại (IDOR — plan C4 N3). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id and o.vendorId = :vendorId")
    Optional<Order> lockForVendor(long id, long vendorId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id")
    Optional<Order> lockById(long id);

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
}
