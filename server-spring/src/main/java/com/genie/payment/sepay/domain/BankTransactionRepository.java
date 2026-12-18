package com.genie.payment.sepay.domain;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BankTransactionRepository extends JpaRepository<BankTransaction, Long> {

    Optional<BankTransaction> findBySepayId(Long sepayId);

    boolean existsBySepayId(Long sepayId);
}
