package com.genie.payment.escrow.domain;

import jakarta.persistence.*;
import java.math.*;
import java.time.*;
import java.util.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;
import org.hibernate.annotations.ColumnDefault;

/**
 * EscrowLedger — sinh từ ENTITY.md (nguồn sự thật), xem plan/2026-11-14/server-spring/implement-entity.md.
 */
@Entity
@Table(name = "escrow_ledgers")
@Getter @Setter @Builder @NoArgsConstructor(access = AccessLevel.PROTECTED) @AllArgsConstructor
public class EscrowLedger {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;                          // Khoá chính

    @Column(unique = true, nullable = false)
    private Long orderId;                     // FK → orders.id, UNIQUE — mỗi đơn đúng 1 bản ghi ký quỹ

    @Column(nullable = false)
    private Long vendorId;                    // FK → users.id — tiền này sẽ về shop nào

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal grossAmount;           // grossAmount = Order.subTotal - Order.discountAmount (KHÔNG gồm shippingFee)

    // Không có cột commissionRate — một đơn có thể gồm nhiều ngành hàng với tỷ lệ khác nhau; tỷ lệ chụp ở từng OrderItem.commissionRate

    @Column(name = "commission_fee", nullable = false, precision = 19, scale = 2)
    private BigDecimal commissionFee;         // Tiền hoa hồng sàn thu = Σ OrderItem.commissionAmount của đơn (khớp tuyệt đối từng dòng)

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal platformShippingFee;   // Phần phí ship sàn trả hộ

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal shopShippingSubsidy;   // Phần phí ship shop tự hỗ trợ khách

    @Builder.Default
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal returnShippingCharge = BigDecimal.ZERO; // Phí ship trả hàng do lỗi của shop (V40) — cộng dồn qua các lần trả, thu khi ký quỹ đóng: ký quỹ → ví → nợ

    @Column(name = "net_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal netAmount;             // SỐ TIỀN THỰC shop được nhận sau tất cả khoản trừ

    @Builder.Default
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal refundedAmount = BigDecimal.ZERO; // Tổng tiền hàng đã hoàn một phần cho khách (mặc định 0) — grossAmount gốc = grossAmount + refundedAmount

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private FundingSource fundingSource;      // NULLABLE (NULL tới lần nạp đầu) — WALLET | ONLINE_GATEWAY | COD_CASH | SPLIT (SPLIT = có từ 2 nguồn khác nhau trở lên)

    @Builder.Default
    @Column(precision = 19, scale = 2, nullable = false)
    @ColumnDefault("0")
    private BigDecimal gatewayFundedAmount = BigDecimal.ZERO; // Phần trả online: VNPay hoặc chuyển khoản VietQR (xác nhận qua SePay)

    @Builder.Default
    @Column(precision = 19, scale = 2, nullable = false)
    @ColumnDefault("0")
    private BigDecimal codFundedAmount = BigDecimal.ZERO; // Tiền COD đã thu nộp (khi kế toán confirm SETTLED)

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private EscrowStatus status;              // PENDING_FUNDING | HELD | FROZEN | RELEASED | REFUNDED | DISPUTED

    private OffsetDateTime fundedAt;          // NULLABLE — Thời điểm fund đủ (chuyển PENDING_FUNDING → HELD)

    private OffsetDateTime codRemittedAt;     // NULLABLE — Thời điểm kế toán xác nhận đã nhận COD

    private OffsetDateTime releaseEligibleAt;  // NULLABLE — Thời điểm ĐỦ ĐIỀU KIỆN giải ngân (hết hạn khiếu nại)

    private OffsetDateTime releasedAt;         // NULLABLE — Thời điểm THỰC SỰ giải ngân

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private EscrowStatus statusBeforeFreeze;  // NULLABLE — trạng thái trước khi Admin phong tỏa, gỡ phong tỏa thì trả về (V32 — plan C8 D13)

    private OffsetDateTime vendorEntitledAt;  // NULLABLE — shop được quyền nhận phần còn lại dù đơn không COMPLETED (V42 — plan sửa sổ cái L01)

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private OffsetDateTime createdAt;          // Thời điểm tạo bút toán ký quỹ
    // ===== Phương thức nghiệp vụ (Domain Methods — ngăn Operations của Class Diagram) =====
    // Getter/Setter do Lombok sinh, KHÔNG vẽ trên diagram; chỉ vẽ các phương thức dưới đây.

    /** Nạp tiền vào ký quỹ — nguồn ONLINE_GATEWAY (VNPay / VietQR qua SePay) hoặc COD_CASH (GHN đã đối soát); chỉ HELD khi tổng đã nạp ≥ grossAmount — UC-PAY-05 */
    public void fund(BigDecimal amount, FundingSource source, OffsetDateTime now) {
        switch (source) {
            case ONLINE_GATEWAY -> this.gatewayFundedAmount = this.gatewayFundedAmount.add(amount);
            case COD_CASH -> this.codFundedAmount = this.codFundedAmount.add(amount);
        }
        this.fundingSource = source;   // MVP: mỗi đơn đúng 1 nguồn tiền (không chia nguồn)
        if (isFullyFunded() && this.status == EscrowStatus.PENDING_FUNDING) {
            this.status = EscrowStatus.HELD;   // chỉ HELD khi đủ grossAmount
            this.fundedAt = now;
        }
    }

    /** Tổng đã nạp từ mọi nguồn */
    private BigDecimal totalFunded() {
        return this.gatewayFundedAmount.add(this.codFundedAmount);
    }

    /** Đã nhận đủ tiền đơn — UC-PAY-05 */
    public boolean isFullyFunded() {
        return totalFunded().compareTo(this.grossAmount) >= 0;
    }

    /** Đặt mốc giải ngân 7 ngày sau DELIVERED — UC-ORD-12 */
    public void scheduleRelease(OffsetDateTime deliveredAt) {
        this.releaseEligibleAt = deliveredAt.plusDays(7);
    }

    /** Đủ điều kiện giải ngân (HELD, đủ tiền, qua 7 ngày) — UC-PAY-07 */
    public boolean isReleasable(OffsetDateTime now) {
        return this.status == EscrowStatus.HELD && isFullyFunded() && this.releaseEligibleAt != null && !this.releaseEligibleAt.isAfter(now);
    }

    /** Giải ngân cho shop — trả về số tiền netAmount hiện hành để Service cộng ví shop (VendorWallet + WalletTransaction) — UC-PAY-07 */
    public BigDecimal release(OffsetDateTime now) {
        if (!isReleasable(now)) throw new IllegalStateException("Chưa đủ điều kiện giải ngân");
        this.status = EscrowStatus.RELEASED;
        this.releasedAt = now;
        return this.netAmount;   // service ghi CREDIT_ESCROW_RELEASE đúng số này (đã trừ phần hoàn một phần nếu có)
    }

    /** Khóa tranh chấp khi khách gửi yêu cầu hoàn tiền (kể cả COD chưa đối soát) — UC-SUP-01 */
    public void dispute() {
        if (this.status != EscrowStatus.HELD && this.status != EscrowStatus.PENDING_FUNDING) throw new IllegalStateException("Không thể tranh chấp ở " + this.status);
        this.status = EscrowStatus.DISPUTED;
    }

    /** Sàn bác khiếu nại → quay về HELD (hoặc PENDING_FUNDING nếu COD chưa nộp) — UC-SUP-03 */
    public void releaseDisputeHold() {
        if (this.status != EscrowStatus.DISPUTED) return;
        this.status = isFullyFunded() ? EscrowStatus.HELD : EscrowStatus.PENDING_FUNDING;
    }

    /**
     * Shop được quyền nhận phần còn lại dù đơn không bao giờ COMPLETED (hoàn do lỗi hãng, thất lạc): đánh dấu và kéo mốc
     * giải ngân về {@code now}. Đang phong tỏa thì job giải ngân làm sau khi gỡ — UC-PAY-07 (V42, policy 9.3)
     */
    public void entitleVendor(OffsetDateTime now) {
        if (this.status == EscrowStatus.RELEASED || this.status == EscrowStatus.REFUNDED) return;
        if (this.vendorEntitledAt == null) this.vendorEntitledAt = now;
        if (this.releaseEligibleAt == null || this.releaseEligibleAt.isAfter(now)) this.releaseEligibleAt = now;
    }

    /** Hoàn một phần: giảm grossAmount và commissionFee đúng bằng phần của các dòng bị trả (refundCommission = Σ OrderItem.commissionAmount × tỷ lệ số lượng trả), tính lại netAmount (khách + shop + sàn = tiền gốc); sau đó releaseDisputeHold() — UC-SUP-04. Ký quỹ FROZEN vẫn hoàn được khi tiền đã ra (policy 9.3): giữ FROZEN, gỡ phong tỏa thì về HELD */
    public void applyPartialRefund(BigDecimal refundGross, BigDecimal refundCommission) {
        if (this.status != EscrowStatus.DISPUTED && this.status != EscrowStatus.HELD && this.status != EscrowStatus.FROZEN) throw new IllegalStateException("Không thể hoàn ở " + this.status);
        if (refundGross.signum() <= 0 || refundGross.compareTo(this.grossAmount) >= 0)
            throw new IllegalArgumentException("Hoàn toàn bộ dùng markRefunded(); hoàn một phần phải 0 < số tiền < grossAmount");
        if (refundCommission.signum() < 0 || refundCommission.compareTo(this.commissionFee) > 0)
            throw new IllegalArgumentException("Hoa hồng hoàn lại không hợp lệ");
        this.refundedAmount = this.refundedAmount.add(refundGross);
        this.grossAmount = this.grossAmount.subtract(refundGross);                 // doanh thu còn lại của shop
        this.commissionFee = this.commissionFee.subtract(refundCommission);        // bỏ đúng hoa hồng của các dòng bị trả (mỗi dòng giữ tỷ lệ ngành hàng riêng)
        this.shopShippingSubsidy = this.shopShippingSubsidy.min(this.grossAmount.subtract(this.commissionFee)); // shop chịu ship tối đa bằng tiền còn lại sau hoa hồng (policy 5.2)
        recomputeNet();
    }

    /**
     * Shop chịu thêm phí vận chuyển (giao lại hàng bị hoàn về — plan 2026-12-18): cộng vào {@code shopShippingSubsidy}, trừ
     * khi giải ngân; không vượt {@code gross − commission} (phần vượt sàn chịu). Trả về số thực cộng.
     */
    public BigDecimal addShopShippingCharge(BigDecimal fee) {
        if (isClosed()) throw new IllegalStateException("Không thể ghi phí ship ở " + this.status);
        if (fee.signum() <= 0) return BigDecimal.ZERO;
        BigDecimal room = this.grossAmount.subtract(this.commissionFee).subtract(this.shopShippingSubsidy).max(BigDecimal.ZERO);
        BigDecimal added = fee.min(room);
        this.shopShippingSubsidy = this.shopShippingSubsidy.add(added);
        recomputeNet();
        return added;
    }

    /** Cộng phí ship trả hàng shop phải chịu — có thể vượt tiền còn lại, phần vượt thu từ ví / ghi nợ khi đóng — UC-SUP-04 (V40) */
    public void addReturnShippingCharge(BigDecimal fee) {
        if (fee.signum() < 0) throw new IllegalArgumentException("Phí ship không được âm");
        this.returnShippingCharge = this.returnShippingCharge.add(fee);
        recomputeNet();
    }

    /** Phần phí ship trả hàng trừ được ngay trong ký quỹ (phần thiếu thu từ ví / ghi nợ) — UC-PAY-07 (V40) */
    public BigDecimal returnChargeCoveredByEscrow() {
        return this.returnShippingCharge.min(this.grossAmount.subtract(this.commissionFee).subtract(this.shopShippingSubsidy).max(BigDecimal.ZERO));
    }

    private void recomputeNet() {
        this.netAmount = this.grossAmount.subtract(this.commissionFee).subtract(this.shopShippingSubsidy).subtract(this.returnShippingCharge).max(BigDecimal.ZERO);
    }

    /** Hoàn tiền cho khách từ ký quỹ — UC-SUP-04. Ký quỹ FROZEN cũng đóng được khi tiền đã ra (policy 9.3) */
    public void markRefunded() {
        if (this.status != EscrowStatus.DISPUTED && this.status != EscrowStatus.HELD && this.status != EscrowStatus.FROZEN) throw new IllegalStateException("Không thể hoàn ở " + this.status);
        this.status = EscrowStatus.REFUNDED;
        this.statusBeforeFreeze = null;
    }

    /** Hoàn một phần lúc đang phong tỏa: phần còn lại thuộc shop, gỡ phong tỏa sẽ về HELD — UC-SUP-04 (policy 9.3) */
    public void closeDisputeWhileFrozen() {
        if (this.status != EscrowStatus.FROZEN) return;
        this.statusBeforeFreeze = isFullyFunded() ? EscrowStatus.HELD : EscrowStatus.PENDING_FUNDING;
    }

    /** Đã giải ngân hoặc đã hoàn hết */
    public boolean isClosed() {
        return this.status == EscrowStatus.RELEASED || this.status == EscrowStatus.REFUNDED;
    }

    /** Đóng ký quỹ chưa nhận đồng nào (đơn COD bị hủy / hoàn về trước khi thu tiền) — không có tiền nên không bút toán — UC-ORD-10 */
    public void closeUnfunded() {
        if (this.status != EscrowStatus.PENDING_FUNDING || totalFunded().signum() > 0) throw new IllegalStateException("Chỉ đóng ký quỹ chưa nhận tiền, đang ở " + this.status);
        this.status = EscrowStatus.REFUNDED;
    }

    /** Admin phong tỏa tạm khi nghi ngờ gian lận (xử lý thủ công) — UC-SUP-03 */
    public void freeze() {
        if (this.status == EscrowStatus.RELEASED || this.status == EscrowStatus.REFUNDED) throw new IllegalStateException("Ký quỹ đã đóng");
        if (this.status == EscrowStatus.FROZEN) return;   // bấm lại → giữ trạng thái đã nhớ
        this.statusBeforeFreeze = this.status;
        this.status = EscrowStatus.FROZEN;
    }

    /** Gỡ phong tỏa → trạng thái trước đó; nếu trước đó chờ nạp mà nay đã đủ tiền (COD đối soát lúc đang phong tỏa) → HELD — UC-SUP-03 (plan C8 D13) */
    public void unfreeze() {
        if (this.status != EscrowStatus.FROZEN) throw new IllegalStateException("Ký quỹ không bị phong tỏa");
        EscrowStatus back = this.statusBeforeFreeze == null ? EscrowStatus.HELD : this.statusBeforeFreeze;
        if (back == EscrowStatus.PENDING_FUNDING && isFullyFunded()) back = EscrowStatus.HELD;
        this.status = back;
        this.statusBeforeFreeze = null;
    }

    /** Khóa tranh chấp khi ký quỹ đang phong tỏa: gỡ phong tỏa sẽ về DISPUTED — UC-SUP-01 (plan C8 D5, D13) */
    public void disputeWhileFrozen() {
        if (this.status != EscrowStatus.FROZEN) throw new IllegalStateException("Ký quỹ không bị phong tỏa");
        this.statusBeforeFreeze = EscrowStatus.DISPUTED;
    }

    /** Đóng tranh chấp khi ký quỹ đang phong tỏa: gỡ phong tỏa sẽ về HELD / PENDING_FUNDING — UC-SUP-03 (plan C8 D8) */
    public void releaseDisputeHoldWhileFrozen() {
        if (this.status != EscrowStatus.FROZEN || this.statusBeforeFreeze != EscrowStatus.DISPUTED) return;
        this.statusBeforeFreeze = isFullyFunded() ? EscrowStatus.HELD : EscrowStatus.PENDING_FUNDING;
    }

    /** Tổng đã nạp từ mọi nguồn = 0 (COD chưa đối soát) — plan C8 D11, D23 */
    public boolean isUnfunded() {
        return totalFunded().signum() == 0;
    }
}
