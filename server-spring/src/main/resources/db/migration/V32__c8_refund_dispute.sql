-- Chuỗi C8 — Trả hàng & hoàn tiền (UC-SUP-01…04; plan 2026-12-04 C8 D4, D9, D10, D11, D13, D14, U02.01)
-- KHÔNG sửa migration đã merge; thay đổi sau = V<n+1>__mo_ta.sql

-- ===== refund_requests =====
ALTER TABLE refund_requests
    ADD COLUMN refund_code               VARCHAR(30),                       -- TRRF{id} — nội dung chuyển khoản hoàn tay (D9)
    ADD COLUMN refund_bank_snapshot_json TEXT,                              -- JSON {bank_code, account_number, account_holder} MÃ HÓA AES-GCM (D9)
    ADD COLUMN refund_bank_masked        VARCHAR(120),                      -- "Vietcombank ••4471" — hiển thị cho khách / shop
    ADD COLUMN customer_note             VARCHAR(500),                      -- ghi chú của khách khi gửi yêu cầu
    ADD COLUMN system_generated          BOOLEAN NOT NULL DEFAULT FALSE,    -- yêu cầu hệ thống do hủy đơn / hãng hoàn hàng (D17)
    ADD COLUMN disputed_at               TIMESTAMPTZ,                       -- lần chuyển DISPUTED gần nhất (API 11.4 opened_at)
    ADD COLUMN escalated_by              VARCHAR(20),                       -- CUSTOMER | VENDOR — ai nhờ sàn
    ADD COLUMN dispute_outcome           VARCHAR(30),                       -- phán quyết gần nhất của sàn (D14)
    ADD COLUMN refund_gross_amount       NUMERIC(19, 2) NOT NULL DEFAULT 0, -- phần tiền hàng rút khỏi ký quỹ (D3, D12)
    ADD COLUMN refund_commission_amount  NUMERIC(19, 2) NOT NULL DEFAULT 0, -- hoa hồng của các dòng bị trả
    ADD COLUMN platform_discount_refund  NUMERIC(19, 2) NOT NULL DEFAULT 0, -- voucher sàn đã phân bổ cho phần trả (đảo chi phí)
    ADD COLUMN coin_refund_amount        NUMERIC(19, 2) NOT NULL DEFAULT 0, -- Điểm đã phân bổ cho phần trả (hoàn lại Điểm)
    ADD COLUMN shipping_refund_amount    NUMERIC(19, 2) NOT NULL DEFAULT 0, -- phí ship khách đã trả được hoàn (trả cả đơn)
    ADD CONSTRAINT uk_refund_requests_refund_code UNIQUE (refund_code),
    ADD CONSTRAINT ck_refund_requests_escalated_by CHECK (escalated_by IN ('CUSTOMER', 'VENDOR')),
    ADD CONSTRAINT ck_refund_requests_dispute_outcome
        CHECK (dispute_outcome IN ('REFUND_NOW', 'RETURN_THEN_REFUND', 'DENY', 'CARRIER_FAULT'));

CREATE INDEX idx_refund_requests_order ON refund_requests (order_id, id DESC);
CREATE INDEX idx_refund_requests_status ON refund_requests (status, updated_at DESC);
CREATE INDEX idx_refund_request_items_request ON refund_request_items (refund_request_id);
CREATE INDEX idx_refund_evidences_request ON refund_evidences (refund_request_id, submission_round, display_order);

-- ===== refund_evidences — ai nộp (D4: shop gửi bằng chứng khi phân xử) =====
ALTER TABLE refund_evidences
    ADD COLUMN uploaded_by_role VARCHAR(20) NOT NULL DEFAULT 'CUSTOMER',
    ADD CONSTRAINT ck_refund_evidences_uploaded_by_role CHECK (uploaded_by_role IN ('CUSTOMER', 'VENDOR'));

-- ===== payment_refunds — hoàn qua API VNPay hoặc chuyển khoản tay (D10, D11) =====
ALTER TABLE payment_refunds
    ALTER COLUMN payment_transaction_id DROP NOT NULL,   -- COD: không có giao dịch cổng
    ALTER COLUMN gateway_refund_id DROP NOT NULL,        -- PENDING / chuyển khoản tay: chưa có mã cổng
    ADD COLUMN method         VARCHAR(30) NOT NULL DEFAULT 'VNPAY_API',
    ADD COLUMN bank_reference VARCHAR(100),               -- mã giao dịch ngân hàng của lệnh chuyển tay (SePay referenceCode)
    ADD COLUMN request_id     VARCHAR(64),               -- vnp_RequestId của lần gọi gần nhất
    ADD COLUMN attempts       INT NOT NULL DEFAULT 0,
    ADD COLUMN failure_reason VARCHAR(255),
    ADD COLUMN created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN completed_at   TIMESTAMPTZ,
    ADD CONSTRAINT ck_payment_refunds_method CHECK (method IN ('VNPAY_API', 'MANUAL_TRANSFER')),
    ADD CONSTRAINT uk_payment_refunds_refund_request UNIQUE (refund_request_id);   -- thử lại dùng chính dòng này

CREATE INDEX idx_payment_refunds_status ON payment_refunds (status, method, created_at);

-- ===== escrow_ledgers — nhớ trạng thái trước khi phong tỏa (D13) =====
ALTER TABLE escrow_ledgers
    ADD COLUMN status_before_freeze VARCHAR(30),
    ADD CONSTRAINT ck_escrow_ledgers_status_before_freeze
        CHECK (status_before_freeze IN ('PENDING_FUNDING', 'HELD', 'DISPUTED'));

-- ===== 3 mã nhật ký mới (README mục 4: chép đủ danh sách) =====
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
    'ESCROW_FROZEN', 'ESCROW_UNFROZEN', 'DISPUTE_RESOLVED'
));
