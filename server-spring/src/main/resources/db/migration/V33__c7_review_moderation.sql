-- Plan 2026-11-28 C7 đánh giá (UC-SOC-03, 04, 05, UC-AI-07 — plan_danh_gia_c7.md D9, D11, D14, D16).
-- Số tạm V31 → V33 (README 2026-11-28 mục 5: V29 / V30 / V31 / V32 đã do C5 / C6 / C4 / C8 chiếm). KHÔNG sửa sau khi merge — thay đổi = V<n+1>.

-- ===== (a) Báo cáo đánh giá: trạng thái xử lý + chống báo cáo trùng (UC-SOC-05, API 7.10, 11.5) =====
ALTER TABLE review_reports
    ADD COLUMN status               VARCHAR(20) NOT NULL DEFAULT 'PENDING',  -- PENDING / RESOLVED_HIDDEN / RESOLVED_KEPT
    ADD COLUMN resolved_by_staff_id BIGINT,                                  -- nhân viên đóng báo cáo
    ADD COLUMN resolved_at          TIMESTAMPTZ;                             -- thời điểm đóng

ALTER TABLE review_reports ADD CONSTRAINT ck_review_reports_status
    CHECK (status IN ('PENDING', 'RESOLVED_HIDDEN', 'RESOLVED_KEPT'));
ALTER TABLE review_reports ADD CONSTRAINT fk_review_reports_resolved_by
    FOREIGN KEY (resolved_by_staff_id) REFERENCES users(id);
-- Mỗi người báo cáo một đánh giá một lần (409 GNE-SOC-4093)
ALTER TABLE review_reports ADD CONSTRAINT uk_review_reports_review_reporter UNIQUE (review_id, reporter_id);
-- Hàng chờ kiểm duyệt: gom báo cáo chờ theo đánh giá
CREATE INDEX idx_review_reports_status_review ON review_reports (status, review_id);

-- ===== (b) Đánh giá: danh sách công khai sắp theo "Hữu ích" + quét lại cảm xúc (UC-SOC-03, UC-AI-07) =====
-- (vendor_id, created_at DESC) đã có ở V9 — idx_product_reviews_vendor_created
CREATE INDEX idx_product_reviews_product_visible_helpful
    ON product_reviews (product_id, is_visible, helpful_count DESC, created_at DESC);
-- SentimentRescanJob: đánh giá có chữ chưa có kết quả PhoBERT
CREATE INDEX idx_product_reviews_sentiment_pending
    ON product_reviews (created_at) WHERE aspect_sentiment_json IS NULL AND comment IS NOT NULL;

-- ===== (c) Thông báo: shop phản hồi đánh giá (UC-SOC-04) =====
-- Chép NGUYÊN danh sách của V27 (V28…V32 không đổi ràng buộc này) rồi thêm REVIEW_REPLIED. Migration sau sửa lại phải chép đủ.
ALTER TABLE notifications DROP CONSTRAINT ck_notifications_type;
ALTER TABLE notifications ADD CONSTRAINT ck_notifications_type CHECK (type IN (
    'ORDER_STATUS_CHANGED', 'KYC_APPROVED', 'KYC_REJECTED', 'PAYMENT_SUCCESS', 'PAYMENT_FAILED', 'ESCROW_RELEASED',
    'WALLET_CREDITED', 'SYSTEM_ALERT', 'REFUND_PROCESSED', 'NEW_PLATFORM_VOUCHER', 'NEW_VENDOR_VOUCHER',
    'NEW_ORDER_FOR_VENDOR', 'FLASH_SALE_REMINDER', 'NEW_DEVICE_LOGIN', 'PRODUCT_APPROVED', 'PRODUCT_REJECTED',
    'CHAT_MESSAGE',
    'REVIEW_REPLIED'
));

-- ===== (d) Nhật ký kiểm toán: "Hiện lại" đánh giá đã ẩn (UC-SOC-05) =====
-- Chép NGUYÊN danh sách của V32 rồi thêm REVIEW_RESTORED.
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
    'FLASH_SALE_CREATED', 'FLASH_SALE_SCHEDULED', 'FLASH_SALE_ENDED', 'FLASH_SALE_ITEM_REVIEWED',
    'COD_RECONCILED',
    'ESCROW_FROZEN', 'ESCROW_UNFROZEN', 'DISPUTE_RESOLVED',
    'REVIEW_RESTORED'
));
