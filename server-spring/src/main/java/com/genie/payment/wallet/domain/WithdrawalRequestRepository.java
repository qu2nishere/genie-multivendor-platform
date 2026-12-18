package com.genie.payment.wallet.domain;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WithdrawalRequestRepository extends JpaRepository<WithdrawalRequest, Long> {

    /** Khóa lệnh rút trước khi duyệt / từ chối / hoàn tất (TS 10 — tránh hai nhân viên / webhook cùng xử lý). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM WithdrawalRequest r WHERE r.id = :id")
    Optional<WithdrawalRequest> lockById(@Param("id") long id);

    /** Ví còn lệnh đang mở (PENDING / APPROVED / PROCESSING) — D4, cổng {@code PayoutAccountGuard}. */
    boolean existsByWalletIdAndStatusIn(Long walletId, Collection<WithdrawalStatus> statuses);
}
