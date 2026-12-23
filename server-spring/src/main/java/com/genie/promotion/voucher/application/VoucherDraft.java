package com.genie.promotion.voucher.application;

import com.genie.promotion.voucher.domain.VoucherTerms;
import java.util.Set;

/** Voucher đã kiểm + chuẩn hóa (plan 2026-11-26 voucher V02.04) — điều kiện + các tập phạm vi. {@code vendorIds} /
 * {@code excludedVendorIds}: {@code shop_id} như client gửi; service đổi sang {@code users.id} bằng {@link #withVendors}. */
public record VoucherDraft(VoucherTerms terms, Set<Long> categoryIds, Set<Long> productIds,
                           Set<Long> excludedCategoryIds, Set<Long> excludedProductIds, Set<Long> vendorIds,
                           Set<Long> excludedVendorIds) {

    VoucherDraft withVendors(Set<Long> vendors, Set<Long> excludedVendors) {
        return new VoucherDraft(terms, categoryIds, productIds, excludedCategoryIds, excludedProductIds, vendors,
                excludedVendors);
    }
}
