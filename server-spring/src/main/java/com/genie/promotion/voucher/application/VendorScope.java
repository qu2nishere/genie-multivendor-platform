package com.genie.promotion.voucher.application;

/** Phạm vi shop của voucher freeship sàn (policy 5.3; API 11.14 {@code vendor_scope}). */
public enum VendorScope {
    /** Toàn sàn (mặc định). */
    ALL,
    /** Chỉ các shop trong {@code vendor_ids}. */
    SELECTED,
    /** Mọi shop trừ {@code excluded_vendor_ids}. */
    EXCLUDED;

    static VendorScope of(VoucherScopes.Sets s) {
        return !s.vendorIds().isEmpty() ? SELECTED : !s.excludedVendorIds().isEmpty() ? EXCLUDED : ALL;
    }
}
