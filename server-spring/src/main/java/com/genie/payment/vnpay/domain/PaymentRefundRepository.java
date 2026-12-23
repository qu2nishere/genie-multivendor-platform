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

    // ===== V44 — lệnh hoàn khoản trả trùng / trả trễ (plan sửa sổ cái L05) =====

    Optional<PaymentRefund> findBySourcePaymentTransactionId(Long sourcePaymentTransactionId);

    boolean existsBySourcePaymentTransactionId(Long sourcePaymentTransactionId);

    java.util.List<PaymentRefund> findByCustomerIdAndPurposeNotOrderByIdDesc(Long customerId, PaymentRefundPurpose purpose);

    @Query("""
            SELECT r FROM PaymentRefund r
            WHERE r.purpose <> com.genie.payment.vnpay.domain.PaymentRefundPurpose.REFUND_REQUEST
              AND (:purpose IS NULL OR r.purpose = :purpose) AND (:status IS NULL OR r.status = :status)
            ORDER BY CASE WHEN r.status = com.genie.payment.vnpay.domain.PaymentRefundStatus.PENDING THEN 0 ELSE 1 END,
                     r.id DESC""")
    org.springframework.data.domain.Page<PaymentRefund> searchCustomerRefunds(@Param("purpose") PaymentRefundPurpose purpose,
                                                                             @Param("status") PaymentRefundStatus status,
                                                                             org.springframework.data.domain.Pageable page);

    @org.springframework.transaction.annotation.Transactional
    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE PaymentRefund r SET r.autoExecute = true WHERE r.id = :id")
    int markAutoExecute(@Param("id") long id);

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
