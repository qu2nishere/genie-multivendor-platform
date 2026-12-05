package com.genie.payment.vnpay.domain;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRefundRepository extends JpaRepository<PaymentRefund, Long> {

    Optional<PaymentRefund> findByRefundRequestId(Long refundRequestId);

    /** Khóa lệnh hoàn (gọi cổng / khớp SePay / xác nhận tay không chồng nhau — plan C8 N4). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM PaymentRefund r WHERE r.id = :id")
    Optional<PaymentRefund> lockById(@Param("id") long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM PaymentRefund r WHERE r.refundRequestId = :refundRequestId")
    Optional<PaymentRefund> lockByRefundRequestId(@Param("refundRequestId") long refundRequestId);
}
