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

    /** Kết quả một lần hãng đền: phần giảm khoản đòi, phần đền dư, phần đền thiếu sàn chấp nhận (policy 9.4). */
    public record Compensation(BigDecimal reduction, BigDecimal excess, BigDecimal shortfall) {
    }

    /**
     * Hãng đền {@code amount} (V45): giảm khoản đòi tối đa bằng phần còn chờ; dư thì ghi nhận dư. Còn thiếu: chấp nhận →
     * {@code SETTLED} (phần thiếu vào Carrier Loss), chờ thêm → giữ {@code OPEN} — UC-PAY-06
     */
    public Compensation compensate(BigDecimal amount, boolean acceptShortfall, OffsetDateTime now) {
        requireStatus(CarrierClaimStatus.OPEN);
        if (amount.signum() <= 0) throw new IllegalArgumentException("Số tiền đền phải > 0");
        BigDecimal out = outstanding();
        BigDecimal reduction = amount.min(out);
        BigDecimal excess = amount.subtract(reduction);
        BigDecimal remaining = out.subtract(reduction);
        BigDecimal shortfall = BigDecimal.ZERO;
        this.compensatedAmount = this.compensatedAmount.add(amount);
        if (remaining.signum() == 0) {
            this.status = CarrierClaimStatus.SETTLED;
        } else if (acceptShortfall) {
            shortfall = remaining;
            this.status = CarrierClaimStatus.SETTLED;
        }
        if (this.status == CarrierClaimStatus.SETTLED) this.reviewedAt = now;
        return new Compensation(reduction, excess, shortfall);
    }

    /** Hãng không đền, sàn chấp nhận mất phần còn lại (V45): {@code OPEN → WRITTEN_OFF}; trả số phải ghi Carrier Loss — UC-PAY-06 */
    public BigDecimal writeOff(String reason, OffsetDateTime now) {
        requireStatus(CarrierClaimStatus.OPEN);
        BigDecimal out = outstanding();
        this.status = CarrierClaimStatus.WRITTEN_OFF;
        this.note = reason;
        this.reviewedAt = now;
        return out;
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
