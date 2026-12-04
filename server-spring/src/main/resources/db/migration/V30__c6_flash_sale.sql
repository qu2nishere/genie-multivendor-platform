-- Plan C6 (UC-PRO-04, 05, 06, 10 — plan/2026-11-28/server-spring/plan_khuyen_mai_khi_mua_c6.md D14): Flash Sale theo
-- BIẾN THỂ, hạn đăng ký + số sản phẩm tối đa mỗi shop, ghi chú duyệt, bảng suất đã giữ / đã mua (chặn 1 suất / người /
-- sản phẩm / chiến dịch), nhật ký FLASH_SALE_*. Số migration tạm theo thứ tự merge (README 2026-11-28 mục 5).

-- Chiến dịch: hạn shop đăng ký (theo ngày VN, hết ngày đó là đóng) + số sản phẩm tối đa mỗi shop (API 11.15)
ALTER TABLE flash_sale_campaigns
    ADD COLUMN registration_deadline DATE,
    ADD COLUMN max_items_per_shop    INT NOT NULL DEFAULT 20;
ALTER TABLE flash_sale_campaigns ADD CONSTRAINT ck_flash_sale_campaigns_max_items CHECK (max_items_per_shop BETWEEN 1 AND 100);
CREATE INDEX idx_flash_sale_campaigns_status_starts ON flash_sale_campaigns (status, starts_at);

-- Item: biến thể (NULL chỉ cho bản ghi cũ trước V30), chủ shop (users.id), ghi chú khi sàn duyệt / từ chối
ALTER TABLE flash_sale_items
    ADD COLUMN product_variant_id BIGINT,
    ADD COLUMN vendor_id          BIGINT,
    ADD COLUMN review_note        VARCHAR(500);
ALTER TABLE flash_sale_items ADD CONSTRAINT fk_flash_sale_items_product_variants
    FOREIGN KEY (product_variant_id) REFERENCES product_variants(id);
ALTER TABLE flash_sale_items ADD CONSTRAINT fk_flash_sale_items_users FOREIGN KEY (vendor_id) REFERENCES users(id);
ALTER TABLE flash_sale_items ADD CONSTRAINT uk_flash_sale_items_campaign_variant UNIQUE (campaign_id, product_variant_id);
ALTER TABLE flash_sale_items ADD CONSTRAINT ck_flash_sale_items_counts
    CHECK (flash_stock >= 0 AND reserved_count >= 0 AND sold_count >= 0 AND reserved_count + sold_count <= flash_stock);
CREATE INDEX idx_flash_sale_items_variant ON flash_sale_items (product_variant_id);
CREATE INDEX idx_flash_sale_items_vendor ON flash_sale_items (vendor_id, campaign_id);

-- Suất Flash Sale của từng người mua: RESERVED (đơn chờ thanh toán) → SOLD (đã trả tiền / COD) hoặc RELEASED (hết hạn / hủy)
CREATE TABLE flash_sale_purchases (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY NOT NULL,
    campaign_id         BIGINT NOT NULL,
    flash_sale_item_id  BIGINT NOT NULL,
    product_variant_id  BIGINT NOT NULL,
    user_id             BIGINT NOT NULL,
    checkout_session_id BIGINT NOT NULL,
    order_id            BIGINT NOT NULL,
    status              VARCHAR(20) NOT NULL,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT pk_flash_sale_purchases PRIMARY KEY (id),
    CONSTRAINT ck_flash_sale_purchases_status CHECK (status IN ('RESERVED', 'SOLD', 'RELEASED'))
);
ALTER TABLE flash_sale_purchases ADD CONSTRAINT fk_flash_sale_purchases_flash_sale_campaigns
    FOREIGN KEY (campaign_id) REFERENCES flash_sale_campaigns(id) ON DELETE CASCADE;
ALTER TABLE flash_sale_purchases ADD CONSTRAINT fk_flash_sale_purchases_flash_sale_items
    FOREIGN KEY (flash_sale_item_id) REFERENCES flash_sale_items(id) ON DELETE CASCADE;
ALTER TABLE flash_sale_purchases ADD CONSTRAINT fk_flash_sale_purchases_product_variants
    FOREIGN KEY (product_variant_id) REFERENCES product_variants(id);
ALTER TABLE flash_sale_purchases ADD CONSTRAINT fk_flash_sale_purchases_users
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;
ALTER TABLE flash_sale_purchases ADD CONSTRAINT fk_flash_sale_purchases_checkout_sessions
    FOREIGN KEY (checkout_session_id) REFERENCES checkout_sessions(id);
ALTER TABLE flash_sale_purchases ADD CONSTRAINT fk_flash_sale_purchases_orders FOREIGN KEY (order_id) REFERENCES orders(id);
-- 1 suất / người / sản phẩm (biến thể) / chiến dịch — suất đã nhả không tính
CREATE UNIQUE INDEX uk_flash_sale_purchases_item_user ON flash_sale_purchases (flash_sale_item_id, user_id)
    WHERE status <> 'RELEASED';
CREATE INDEX idx_flash_sale_purchases_session ON flash_sale_purchases (checkout_session_id);
CREATE INDEX idx_flash_sale_purchases_order ON flash_sale_purchases (order_id);

-- Nhật ký hệ thống: 4 mã FLASH_SALE_* (chép đủ danh sách của V27 rồi thêm)
ALTER TABLE system_logs DROP CONSTRAINT ck_system_logs_action_type;
ALTER TABLE system_logs ADD CONSTRAINT ck_system_logs_action_type CHECK (action_type IN (
    'LOGIN_SUCCESS', 'LOGIN_FAILED', 'ACCOUNT_LOCKED', 'ACCOUNT_SUSPENDED', 'ACCOUNT_REACTIVATED',
    'KYC_SUBMITTED', 'KYC_APPROVED', 'KYC_REJECTED', 'ORDER_STATUS_CHANGED', 'ESCROW_RELEASED',
    'PAYOUT_APPROVED', 'PAYOUT_REJECTED', 'REFUND_PROCESSED', 'REVIEW_HIDDEN', 'COMMISSION_UPDATED',
    'PERMISSION_GRANTED', 'PERMISSION_REVOKED', 'RBAC_ROLE_CHANGED', 'STAFF_INVITED', 'PII_ANONYMIZED',
    'ACCESS_DENIED', 'PRODUCT_MODERATED',
    'PASSWORD_CHANGED', 'PASSWORD_RESET', 'EMAIL_CHANGED', 'OAUTH_LINKED', 'OAUTH_UNLINKED', 'SESSION_REVOKED',
    'ACCOUNT_DELETION_REQUESTED', 'ACCOUNT_DELETION_CANCELLED',
    'BANNER_CHANGED',
    'KYC_SUPPLEMENT_REQUESTED', 'KYC_REQUEUED', 'KYC_DOCUMENT_VIEWED', 'PAYOUT_ACCOUNT_CHANGED',
    'BANNER_CREATED', 'BANNER_UPDATED', 'BANNER_ACTIVATED', 'BANNER_DEACTIVATED', 'BANNER_DELETED',
    'PLATFORM_NOTIFICATION_PUBLISHED', 'PLATFORM_NOTIFICATION_UPDATED', 'PLATFORM_NOTIFICATION_DELETED',
    'VOUCHER_CREATED', 'VOUCHER_UPDATED', 'VOUCHER_DISABLED', 'VOUCHER_DELETED',
    'FLASH_SALE_CREATED', 'FLASH_SALE_SCHEDULED', 'FLASH_SALE_ENDED', 'FLASH_SALE_ITEM_REVIEWED'
));

-- Lượt dùng voucher theo phiên — hoàn khi hết hạn / hủy đọc theo phiên
CREATE INDEX IF NOT EXISTS idx_voucher_usages_session ON voucher_usages (checkout_session_id);
CREATE INDEX IF NOT EXISTS idx_order_discounts_order ON order_discounts (order_id);
