-- Plan C4 (UC-LOG-16, 01, 02, 15, 03): tự xác nhận / đang bàn giao trên đơn, phí thật + phiếu trên vận đơn, khóa chống trùng
-- sự kiện hãng, mã nhật ký COD_RECONCILED. Các mốc confirmed_at / cancel_* / ready_for_pickup_at đã có ở V29 (C5).

ALTER TABLE orders
    ADD COLUMN auto_confirmed       BOOLEAN NOT NULL DEFAULT FALSE,   -- sàn tự xác nhận sau 24 giờ (UC-VND-08 đếm)
    ADD COLUMN shipment_claim_until TIMESTAMPTZ;                      -- đang gọi hãng tạo vận đơn tới lúc này

ALTER TABLE shipment_trackings
    ADD COLUMN label_object_key    VARCHAR(500),     -- phiếu PDF lưu Silo (DATN; TLCN sinh mỗi lần in)
    ADD COLUMN shipping_fee_actual NUMERIC(19, 2),   -- phí thật hãng tính khi tạo vận đơn (C3 đọc khi giải ngân)
    ADD CONSTRAINT uk_shipment_carrier_tracking UNIQUE (carrier_type, tracking_code);

ALTER TABLE shipment_events
    ADD COLUMN carrier_event_id VARCHAR(255),        -- mã vận đơn|trạng thái|thời điểm — chống trùng webhook
    ADD CONSTRAINT uk_shipment_carrier_event UNIQUE (shipment_id, carrier_event_id);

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
    'COD_RECONCILED'
));
