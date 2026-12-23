package com.genie.payment.settlement.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.*;

/** Dòng chi tiết phiếu tất toán: một đơn được trả phí ship hoặc một khoản đòi được đền (ENTITY 6.12; V45). */
@Entity
@Table(name = "ledger_settlement_items")
@Getter @Setter @Builder @NoArgsConstructor(access = AccessLevel.PROTECTED) @AllArgsConstructor
public class LedgerSettlementItem {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long settlementId;

    private Long orderId;                     // NULLABLE — CARRIER_PAYMENT

    private Long carrierClaimId;              // NULLABLE — CARRIER_COMPENSATION

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;
}
