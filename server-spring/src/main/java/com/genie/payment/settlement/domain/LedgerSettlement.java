package com.genie.payment.settlement.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

/**
 * Phiếu tất toán (ENTITY 6.12; V45; policy 9.4): gắn đúng một giao dịch ngân hàng thật, ghi một nhóm bút toán {@code SETTLEMENT}
 * có {@code order_id = NULL}. Phiếu trả hãng chờ chuyển khoản {@code TRST{id}} ở {@code PENDING}.
 */
@Entity
@Table(name = "ledger_settlements")
@Getter @Setter @Builder @NoArgsConstructor(access = AccessLevel.PROTECTED) @AllArgsConstructor
public class LedgerSettlement {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;                      // STL-yyyyMMdd-{id}

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private SettlementKind kind;

    @Column(nullable = false, length = 30)
    private String counterparty;              // VNPAY | GHN | GHTK | …

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal settledAmount;         // số trừ khỏi tài khoản trung gian

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal bankAmount;            // tiền ngân hàng thực nhận / thực chi

    @Builder.Default
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal differenceAmount = BigDecimal.ZERO;   // bankAmount − settledAmount

    @Column(length = 500)
    private String differenceReason;          // NULLABLE

    @Column(unique = true)
    private Long bankTransactionId;           // NULLABLE tới khi POSTED

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SettlementStatus status;

    @Column(nullable = false)
    private Long createdBy;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    private OffsetDateTime postedAt;          // NULLABLE

    @Version
    @Column(nullable = false)
    private Long version;

    /** Đã ghi sổ với giao dịch ngân hàng thật */
    public void post(long bankTransactionId, OffsetDateTime now) {
        if (this.status != SettlementStatus.PENDING) throw new IllegalStateException("Phiếu " + this.code + " đang " + this.status);
        this.bankTransactionId = bankTransactionId;
        this.status = SettlementStatus.POSTED;
        this.postedAt = now;
    }

    /** Hủy phiếu chưa chuyển khoản */
    public void cancel() {
        if (this.status != SettlementStatus.PENDING) throw new IllegalStateException("Phiếu " + this.code + " đang " + this.status);
        this.status = SettlementStatus.CANCELLED;
    }

    /** Nội dung chuyển khoản trả hãng */
    public String transferCode() {
        return "TRST" + this.id;
    }
}
