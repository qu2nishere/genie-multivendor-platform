package com.genie.payment.claim.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * Khoản đòi hãng vận chuyển — chứng từ của {@code CARRIER_CLAIM_RECEIVABLE} (ENTITY 6.11; V43; policy 10.6). Ghi sổ đúng số sàn
 * đã ứng ({@code advancedAmount}, S6); {@code suggestedAmount} chỉ để gợi ý mức nên đòi.
 */
@Entity
@Table(name = "carrier_claims")
@Getter @Setter @Builder @NoArgsConstructor(access = AccessLevel.PROTECTED) @AllArgsConstructor
public class CarrierClaim {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long orderId;                     // FK → orders.id

    private Long shipmentId;                  // NULLABLE — vận đơn bị mất (bắt buộc với LOST_*)

    private Long refundRequestId;             // NULLABLE — yêu cầu trả hàng (vỡ khi giao / mất chiều về / yêu cầu hệ thống)

    @Column(nullable = false, length = 30)
    private String carrierType;               // hãng phải đền (tên CarrierType — payment không import shipping..domain)

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CarrierClaimKind kind;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CarrierClaimStatus status;

    @Builder.Default
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal advancedAmount = BigDecimal.ZERO;     // sàn đã ứng = số ghi Nợ CARRIER_CLAIM_RECEIVABLE

    @Builder.Default
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal suggestedAmount = BigDecimal.ZERO;    // mức nên đòi (tiền hàng + ship) — không ghi sổ

    @Builder.Default
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal compensatedAmount = BigDecimal.ZERO;  // hãng đã đền

    private Long reviewedBy;                  // NULLABLE

    private OffsetDateTime reviewedAt;        // NULLABLE

    @Column(length = 500)
    private String note;                      // NULLABLE

    @Builder.Default
    @Column(nullable = false)
    private Integer remindersSent = 0;        // đã nhắc mốc 24 / 48 giờ

    @Column(length = 30)
    private String shipmentStatusBefore;      // NULLABLE — trạng thái vận đơn trước khi LOST

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private OffsetDateTime updatedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    /** Nhân viên xác nhận hàng mất thật: chờ xác minh → đang đòi */
    public void confirm(long staffId, OffsetDateTime now) {
        requireStatus(CarrierClaimStatus.PENDING_REVIEW);
        this.status = CarrierClaimStatus.OPEN;
        this.reviewedBy = staffId;
        this.reviewedAt = now;
    }

    /** Hãng tìm lại được hàng: chờ xác minh → bỏ qua */
    public void dismiss(long staffId, String note, OffsetDateTime now) {
        requireStatus(CarrierClaimStatus.PENDING_REVIEW);
        this.status = CarrierClaimStatus.DISMISSED;
        this.reviewedBy = staffId;
        this.reviewedAt = now;
        this.note = note;
    }

    /** Sàn ứng thêm tiền thay hãng (hoàn khách / nạp ký quỹ) */
    public void addAdvance(BigDecimal amount) {
        if (amount.signum() <= 0) return;
        if (this.status != CarrierClaimStatus.OPEN) throw new IllegalStateException("Khoản đòi " + this.id + " đang " + this.status);
        this.advancedAmount = this.advancedAmount.add(amount);
    }

    /** Phần sàn còn chờ hãng đền */
    public BigDecimal outstanding() {
        return this.advancedAmount.subtract(this.compensatedAmount).max(BigDecimal.ZERO);
    }

    public boolean isPendingReview() {
        return this.status == CarrierClaimStatus.PENDING_REVIEW;
    }

    private void requireStatus(CarrierClaimStatus expected) {
        if (this.status != expected) throw new IllegalStateException("Khoản đòi " + this.id + " đang " + this.status);
    }
}
