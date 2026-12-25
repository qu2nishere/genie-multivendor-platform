-- Phạm vi shop của voucher freeship sàn (policy 5.3; plan 2026-12-22 P05.01; ENTITY.md 4.4).
-- Không có dòng nào ở cả hai bảng = toàn sàn, nên voucher cũ giữ nguyên hành vi. Shop vừa được chọn vừa bị loại → bị loại.
-- vendor_id = users.id của chủ shop (như vouchers.vendor_id), KHÔNG phải vendor_profiles.id.

-- VoucherVendor
CREATE TABLE voucher_vendors (
    voucher_id BIGINT NOT NULL,
    vendor_id BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_voucher_vendors PRIMARY KEY (voucher_id, vendor_id),
    CONSTRAINT fk_voucher_vendors_vouchers FOREIGN KEY (voucher_id) REFERENCES vouchers(id) ON DELETE CASCADE,
    CONSTRAINT fk_voucher_vendors_users FOREIGN KEY (vendor_id) REFERENCES users(id)
);
CREATE INDEX idx_voucher_vendors_vendor_id ON voucher_vendors (vendor_id);

-- VoucherExcludedVendor
CREATE TABLE voucher_excluded_vendors (
    voucher_id BIGINT NOT NULL,
    vendor_id BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_voucher_excluded_vendors PRIMARY KEY (voucher_id, vendor_id),
    CONSTRAINT fk_voucher_excluded_vendors_vouchers FOREIGN KEY (voucher_id) REFERENCES vouchers(id) ON DELETE CASCADE,
    CONSTRAINT fk_voucher_excluded_vendors_users FOREIGN KEY (vendor_id) REFERENCES users(id)
);
CREATE INDEX idx_voucher_excluded_vendors_vendor_id ON voucher_excluded_vendors (vendor_id);
