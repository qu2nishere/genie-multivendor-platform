package com.genie.promotion.voucher.domain;

import java.io.Serializable;
import java.util.Objects;
import lombok.*;

/**
 * Khóa gộp của VoucherExcludedVendor (@IdClass) — trường trùng tên & kiểu với các trường @Id của entity (implement-entity.md D4).
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class VoucherExcludedVendorId implements Serializable {

    private Long voucherId;
    private Long vendorId;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof VoucherExcludedVendorId that)) return false;
        return Objects.equals(voucherId, that.voucherId) && Objects.equals(vendorId, that.vendorId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(voucherId, vendorId);
    }
}
