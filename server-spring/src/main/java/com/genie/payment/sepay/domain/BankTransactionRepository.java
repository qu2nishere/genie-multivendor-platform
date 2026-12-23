package com.genie.payment.sepay.domain;

import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BankTransactionRepository extends JpaRepository<BankTransaction, Long> {

    Optional<BankTransaction> findBySepayId(Long sepayId);

    boolean existsBySepayId(Long sepayId);

    /** Khóa dòng trước khi khớp lại — hai luồng cùng khớp một giao dịch chỉ ghi một lần (plan sửa sổ cái L02.02). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM BankTransaction b WHERE b.id = :id")
    Optional<BankTransaction> lockById(@Param("id") long id);

    /** Giao dịch chưa khớp vì lỗi tạm ({@code note} bắt đầu {@code ERROR:}) từ {@code since} — job khớp lại (L02.03). */
    @Query("""
            SELECT b.id FROM BankTransaction b
            WHERE b.status = com.genie.payment.sepay.domain.BankTransactionStatus.UNMATCHED
              AND b.note LIKE 'ERROR:%' AND b.createdAt >= :since
            ORDER BY b.id""")
    List<Long> findErrorIdsSince(@Param("since") OffsetDateTime since, Pageable page);

    /** Danh sách cho màn "Giao dịch chưa khớp" (API 11.20) — mới nhất trước. */
    @Query("""
            SELECT b FROM BankTransaction b
            WHERE b.status = :status AND (:type IS NULL OR b.transferType = :type)
            ORDER BY b.id DESC""")
    Page<BankTransaction> search(@Param("status") BankTransactionStatus status, @Param("type") TransferType type,
                                 Pageable page);
}
