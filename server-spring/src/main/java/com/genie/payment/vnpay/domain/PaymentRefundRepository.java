package com.genie.payment.vnpay.domain;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRefundRepository extends JpaRepository<PaymentRefund, Long> {

    Optional<PaymentRefund> findByRefundRequestId(Long refundRequestId);

    /** Mã hoàn này đã ghi cho lệnh khác? Một giao dịch trả cho nhiều đơn con thì {@code querydr} có thể trả lần hoàn của đơn khác. */
    boolean existsByGatewayRefundIdAndIdNot(String gatewayRefundId, Long id);

    /** Khóa lệnh hoàn (gọi cổng / khớp SePay / xác nhận tay không chồng nhau — plan C8 N4). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM PaymentRefund r WHERE r.id = :id")
    Optional<PaymentRefund> lockById(@Param("id") long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM PaymentRefund r WHERE r.refundRequestId = :refundRequestId")
    Optional<PaymentRefund> lockByRefundRequestId(@Param("refundRequestId") long refundRequestId);

    /**
     * Lệnh VNPay còn {@code PENDING} tạo trước {@code before} (job đồng bộ — plan sửa sổ cái L02.05): chưa gọi cổng lần nào
     * ({@code attempts = 0}) hoặc đã gọi mà chưa có kết quả.
     */
    @Query("""
            SELECT r.id FROM PaymentRefund r
            WHERE r.status = com.genie.payment.vnpay.domain.PaymentRefundStatus.PENDING
              AND r.method = com.genie.payment.vnpay.domain.PaymentRefundMethod.VNPAY_API
              AND r.createdAt <= :before
            ORDER BY r.id""")
    java.util.List<Long> findPendingGatewayIds(@Param("before") java.time.OffsetDateTime before,
                                               org.springframework.data.domain.Pageable page);
}
