package com.genie.payment.escrow.domain;

import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EscrowLedgerRepository extends JpaRepository<EscrowLedger, Long> {

    Optional<EscrowLedger> findByOrderId(Long orderId);

    List<EscrowLedger> findByOrderIdIn(Collection<Long> orderIds);

    /** Khóa ký quỹ của một đơn (giải ngân ngay — UC-ORD-11; chờ nếu cron đang giữ). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM EscrowLedger e WHERE e.orderId = :orderId")
    Optional<EscrowLedger> lockByOrderId(@Param("orderId") long orderId);

    /** Khóa ký quỹ theo id (phong tỏa / gỡ phong tỏa — API 11.4; plan C8 D13). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM EscrowLedger e WHERE e.id = :id")
    Optional<EscrowLedger> lockById(@Param("id") long id);

    /**
     * Ký quỹ tới hạn giải ngân (UC-PAY-07; plan C3 D15): {@code HELD}, {@code release_eligible_at <= now}, đơn đã
     * {@code COMPLETED} (read-model bảng orders — payment không import order..domain) <b>hoặc</b> shop đã được quyền nhận
     * tiền ({@code vendor_entitled_at}, V42 — đơn hoàn do lỗi hãng / thất lạc không bao giờ {@code COMPLETED}). Index
     * {@code idx_escrow_ledgers_held_release}, {@code idx_escrow_ledgers_entitled_release}.
     */
    @Query(value = """
            SELECT e.id FROM escrow_ledgers e JOIN orders o ON o.id = e.order_id
            WHERE e.status = 'HELD' AND e.release_eligible_at <= :now
              AND (o.status = 'COMPLETED' OR e.vendor_entitled_at IS NOT NULL)
            ORDER BY e.release_eligible_at, e.id LIMIT :limit""", nativeQuery = true)
    List<Long> findReleasableIds(@Param("now") OffsetDateTime now, @Param("limit") int limit);

    /**
     * Đơn có lệnh hoàn đang chạy (policy 9.3; plan sửa sổ cái L01.04): lệnh {@code PENDING}, hoặc lệnh VNPay {@code FAILED}
     * của yêu cầu còn {@code APPROVED} (chưa chắc tiền đã ra hay chưa). Read-model {@code refund_requests} — payment không
     * import support.
     */
    @Query(value = """
            SELECT count(*) > 0 FROM payment_refunds pr JOIN refund_requests r ON r.id = pr.refund_request_id
            WHERE r.order_id = :orderId
              AND (pr.status = 'PENDING' OR (pr.status = 'FAILED' AND pr.method = 'VNPAY_API' AND r.status = 'APPROVED'))""",
            nativeQuery = true)
    boolean hasRefundInFlight(@Param("orderId") long orderId);

    /** Khóa một ký quỹ để giải ngân; luồng khác đang giữ (releaseNow / instance khác) → rỗng, để lượt sau. */
    @Query(value = "SELECT * FROM escrow_ledgers WHERE id = :id AND status = 'HELD' FOR UPDATE SKIP LOCKED",
            nativeQuery = true)
    Optional<EscrowLedger> lockHeldSkipLocked(@Param("id") long id);

    /** Mã đơn để ghi sổ cái / nhật ký (read-model bảng orders — payment không import order..domain). */
    @Query(value = "SELECT order_code FROM orders WHERE id = :orderId", nativeQuery = true)
    Optional<String> orderCodeOf(@Param("orderId") long orderId);

    /** Đơn đã {@code COMPLETED} chưa (read-model) — giải ngân chỉ cho đơn hoàn tất (UC-PAY-07 tiền điều kiện). */
    @Query(value = "SELECT count(*) > 0 FROM orders WHERE id = :orderId AND status = 'COMPLETED'", nativeQuery = true)
    boolean isOrderCompleted(@Param("orderId") long orderId);
}
