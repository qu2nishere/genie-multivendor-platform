package com.genie.payment.vnpay.domain;

import com.genie.common.domain.PaymentStatus;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {

    /** Giao dịch mới nhất của phiên (6.11 — vẽ lại QR / cổng; plan C3 D6). */
    Optional<PaymentTransaction> findFirstByCheckoutSessionIdOrderByIdDesc(Long checkoutSessionId);

    List<PaymentTransaction> findByCheckoutSessionIdAndStatusIn(Long checkoutSessionId, Collection<PaymentStatus> statuses);

    /** Khóa dòng giao dịch khi IPN / webhook xử lý — IPN gửi lại song song chỉ một luồng đi tiếp (plan C3 D5, N10). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PaymentTransaction p WHERE p.id = :id")
    Optional<PaymentTransaction> lockById(@Param("id") long id);
}
