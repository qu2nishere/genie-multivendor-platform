package com.genie.promotion.voucher.domain;

import jakarta.persistence.*;
import java.math.*;
import java.time.*;
import java.util.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

/**
 * VoucherExcludedVendor — sinh từ ENTITY.md (nguồn sự thật), xem migration V39.
 * D2: bỏ trường điều hướng sang module khác: vendor — dùng cột Long *Id tương ứng.
 */
@Entity
@Table(name = "voucher_excluded_vendors")
@IdClass(VoucherExcludedVendorId.class)      // Khoá chính GỘP (composite key) 2 cột
@Getter @Setter @Builder @NoArgsConstructor(access = AccessLevel.PROTECTED) @AllArgsConstructor
public class VoucherExcludedVendor {

    @Id
    @Column(name = "voucher_id")   // D8: trùng tên logic với @JoinColumn chỉ-đọc
    private Long voucherId;                   // FK → vouchers.id — phần 1 của khoá chính

    @Id
    private Long vendorId;                   // FK → users.id (chủ shop) — phần 2 của khoá chính

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private OffsetDateTime createdAt;          // Thời điểm gắn shop BỊ LOẠI TRỪ khỏi voucher freeship sàn (@CreationTimestamp)

    // ===== QUAN HỆ =====
    // ===== Phương thức nghiệp vụ (Domain Methods — ngăn Operations của Class Diagram) =====
    // Getter/Setter do Lombok sinh, KHÔNG vẽ trên diagram; chỉ vẽ các phương thức dưới đây.

    /** Phạm vi loại trừ shop của voucher freeship sàn — UC-PRO-02 */
    public boolean matches(Long vendorId) {
        return this.vendorId.equals(vendorId);
    }
}
