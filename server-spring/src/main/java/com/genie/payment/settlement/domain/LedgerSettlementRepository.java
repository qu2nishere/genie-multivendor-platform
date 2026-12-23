package com.genie.payment.settlement.domain;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LedgerSettlementRepository extends JpaRepository<LedgerSettlement, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM LedgerSettlement s WHERE s.id = :id")
    Optional<LedgerSettlement> lockById(@Param("id") long id);

    boolean existsByBankTransactionId(Long bankTransactionId);

    @Query("""
            SELECT s FROM LedgerSettlement s
            WHERE (:kind IS NULL OR s.kind = :kind) AND (:status IS NULL OR s.status = :status)
            ORDER BY s.id DESC""")
    Page<LedgerSettlement> search(@Param("kind") SettlementKind kind, @Param("status") SettlementStatus status,
                                  Pageable page);
}
