package com.genie.payment.wallet.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Khoản shop nợ sàn (ENTITY 6.9; policy 11.4): phí ship trả hàng mà ký quỹ và ví không đủ trả. */
@Entity
@Table(name = "vendor_debts")
@Getter @Setter @Builder @NoArgsConstructor(access = AccessLevel.PROTECTED) @AllArgsConstructor
public class VendorDebt {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;                          // Khoá chính

    @Column(nullable = false)
    private Long vendorId;                    // FK → users.id — shop nợ

    @Column(nullable = false, unique = true)
    private Long orderId;                     // FK → orders.id, UNIQUE — ký quỹ của đơn chỉ đóng một lần

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;                // Số nợ ban đầu

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal remaining;             // Còn phải trả

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VendorDebtStatus status;          // OPEN / SETTLED

    @Column(nullable = false, updatable = false)
    private OffsetDateTime createdAt;         // Thời điểm phát sinh

    private OffsetDateTime settledAt;         // NULLABLE — thời điểm trả hết

    @Version
    @Column(nullable = false)
    private Long version;                     // Optimistic Lock

    /** Ghi nợ mới — UC-SUP-04 */
    public static VendorDebt open(long vendorId, long orderId, BigDecimal amount, OffsetDateTime now) {
        if (amount.signum() <= 0) throw new IllegalArgumentException("Số nợ phải > 0");
        return VendorDebt.builder().vendorId(vendorId).orderId(orderId).amount(amount).remaining(amount)
                .status(VendorDebtStatus.OPEN).createdAt(now).build();
    }

    /** Trả tối đa {@code available}; trả về số thực trả — UC-PAY-07 */
    public BigDecimal repay(BigDecimal available, OffsetDateTime now) {
        BigDecimal paid = this.remaining.min(available.max(BigDecimal.ZERO));
        this.remaining = this.remaining.subtract(paid);
        if (this.remaining.signum() == 0 && this.status == VendorDebtStatus.OPEN) {
            this.status = VendorDebtStatus.SETTLED;
            this.settledAt = now;
        }
        return paid;
    }
}
