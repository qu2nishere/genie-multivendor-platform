package com.genie.payment.settlement.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LedgerSettlementItemRepository extends JpaRepository<LedgerSettlementItem, Long> {

    List<LedgerSettlementItem> findBySettlementIdOrderByIdAsc(Long settlementId);
}
