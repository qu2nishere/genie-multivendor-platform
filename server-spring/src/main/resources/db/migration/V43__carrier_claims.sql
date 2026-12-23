-- Khoản đòi hãng vận chuyển (plan sửa sổ cái L03.01; policy 10.6; ENTITY 6.11). Mỗi đồng CARRIER_CLAIM_RECEIVABLE trên sổ cái
-- có một khoản đòi làm chứng từ: hàng thất lạc chiều đi / chiều về (chờ nhân viên xác minh) hoặc vỡ khi giao (sàn ứng tiền).
CREATE TABLE carrier_claims (
    id                     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id               BIGINT        NOT NULL REFERENCES orders (id),
    shipment_id            BIGINT        NULL REFERENCES shipment_trackings (id),
    refund_request_id      BIGINT        NULL REFERENCES refund_requests (id),
    carrier_type           VARCHAR(30)   NOT NULL,
    kind                   VARCHAR(30)   NOT NULL,
    status                 VARCHAR(20)   NOT NULL,
    advanced_amount        NUMERIC(19, 2) NOT NULL DEFAULT 0,
    suggested_amount       NUMERIC(19, 2) NOT NULL DEFAULT 0,
    compensated_amount     NUMERIC(19, 2) NOT NULL DEFAULT 0,
    reviewed_by            BIGINT        NULL,
    reviewed_at            TIMESTAMPTZ   NULL,
    note                   VARCHAR(500)  NULL,
    reminders_sent         INT           NOT NULL DEFAULT 0,
    shipment_status_before VARCHAR(30)   NULL,
    created_at             TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version                BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT ck_carrier_claims_carrier CHECK (carrier_type IN ('GHN', 'GHTK', 'VIETTEL_POST', 'JNT_EXPRESS', 'GENIE_EXPRESS')),
    CONSTRAINT ck_carrier_claims_kind CHECK (kind IN ('LOST_OUTBOUND', 'LOST_RETURN', 'DELIVERED_DAMAGED')),
    CONSTRAINT ck_carrier_claims_status CHECK (status IN ('PENDING_REVIEW', 'OPEN', 'SETTLED', 'WRITTEN_OFF', 'DISMISSED')),
    CONSTRAINT ck_carrier_claims_amounts CHECK (advanced_amount >= 0 AND suggested_amount >= 0 AND compensated_amount >= 0),
    CONSTRAINT ck_carrier_claims_reminders CHECK (reminders_sent BETWEEN 0 AND 2),
    CONSTRAINT ck_carrier_claims_lost_shipment CHECK (kind = 'DELIVERED_DAMAGED' OR shipment_id IS NOT NULL)
);

COMMENT ON TABLE carrier_claims IS 'Khoản đòi hãng vận chuyển — chứng từ của CARRIER_CLAIM_RECEIVABLE (policy 10.6, 9.4)';

-- Webhook "lost" gửi lại không tạo khoản đòi thứ hai cho cùng vận đơn
CREATE UNIQUE INDEX uk_carrier_claims_lost_shipment ON carrier_claims (shipment_id)
    WHERE kind IN ('LOST_OUTBOUND', 'LOST_RETURN');
-- Mỗi yêu cầu trả hàng lỗi hãng (vỡ khi giao) một khoản đòi
CREATE UNIQUE INDEX uk_carrier_claims_damaged_request ON carrier_claims (refund_request_id)
    WHERE kind = 'DELIVERED_DAMAGED';
CREATE INDEX idx_carrier_claims_status ON carrier_claims (status, created_at);
CREATE INDEX idx_carrier_claims_order ON carrier_claims (order_id);

-- Điền khoản OPEN cho số dư CARRIER_CLAIM_RECEIVABLE đã ghi trước bản này (lỗi hãng sau khi giao — plan C8 D14)
INSERT INTO carrier_claims (order_id, refund_request_id, carrier_type, kind, status, advanced_amount, suggested_amount,
                            created_at, updated_at)
SELECT l.order_id,
       r.id,
       coalesce((SELECT s.carrier_type FROM shipment_trackings s
                 WHERE s.order_id = l.order_id AND s.direction = 'OUTBOUND' AND s.carrier_type IS NOT NULL
                 ORDER BY s.id DESC LIMIT 1), 'GHN'),
       'DELIVERED_DAMAGED',
       'OPEN',
       sum(l.debit) - sum(l.credit),
       sum(l.debit) - sum(l.credit),
       min(l.created_at),
       min(l.created_at)
FROM financial_ledger l
JOIN refund_requests r ON r.refund_code = l.reference_id AND r.order_id = l.order_id
WHERE l.account = 'CARRIER_CLAIM_RECEIVABLE'
GROUP BY l.order_id, r.id
HAVING sum(l.debit) - sum(l.credit) > 0;

-- Nhật ký nhân viên xác nhận / bỏ qua hàng thất lạc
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
    'REVIEW_RESTORED', 'REFUND_SWITCHED_TO_TRANSFER',
    'ESCROW_REFUNDED_WHILE_FROZEN',
    'PARCEL_LOST_CONFIRMED', 'PARCEL_LOST_DISMISSED'
));
