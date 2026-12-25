-- Tất toán các tài khoản trung gian của sổ cái (plan sửa sổ cái L06.01; policy 9.4; ENTITY 6.12).
-- Bút toán tất toán để order_id = NULL: ShippingCostLedger cộng mọi dòng SHIPPING_PAYABLE theo order_id để biết đã ghi nợ hãng
-- bao nhiêu — gắn order_id vào bút toán trả hãng thì lần đóng ký quỹ sau sẽ ghi phí ship lần hai. Chi tiết theo đơn nằm ở
-- ledger_settlement_items.
CREATE TABLE ledger_settlements (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code                VARCHAR(40)    NOT NULL,
    kind                VARCHAR(30)    NOT NULL,
    counterparty        VARCHAR(30)    NOT NULL,
    settled_amount      NUMERIC(19, 2) NOT NULL,
    bank_amount         NUMERIC(19, 2) NOT NULL,
    difference_amount   NUMERIC(19, 2) NOT NULL DEFAULT 0,
    difference_reason   VARCHAR(500)   NULL,
    bank_transaction_id BIGINT         NULL REFERENCES bank_transactions (id),
    status              VARCHAR(20)    NOT NULL,
    created_by          BIGINT         NOT NULL REFERENCES users (id),
    created_at          TIMESTAMPTZ    NOT NULL DEFAULT now(),
    posted_at           TIMESTAMPTZ    NULL,
    version             BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT uk_ledger_settlements_code UNIQUE (code),
    CONSTRAINT uk_ledger_settlements_bank_tx UNIQUE (bank_transaction_id),
    CONSTRAINT ck_ledger_settlements_kind CHECK (kind IN ('GATEWAY_PAYOUT', 'CARRIER_PAYMENT', 'CARRIER_COMPENSATION')),
    CONSTRAINT ck_ledger_settlements_status CHECK (status IN ('PENDING', 'POSTED', 'CANCELLED')),
    CONSTRAINT ck_ledger_settlements_amounts CHECK (settled_amount >= 0 AND bank_amount > 0),
    CONSTRAINT ck_ledger_settlements_posted CHECK (status <> 'POSTED' OR (bank_transaction_id IS NOT NULL AND posted_at IS NOT NULL))
);

CREATE TABLE ledger_settlement_items (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    settlement_id    BIGINT         NOT NULL REFERENCES ledger_settlements (id),
    order_id         BIGINT         NULL REFERENCES orders (id),
    carrier_claim_id BIGINT         NULL REFERENCES carrier_claims (id),
    amount           NUMERIC(19, 2) NOT NULL,
    CONSTRAINT ck_ledger_settlement_items_target CHECK ((order_id IS NULL) <> (carrier_claim_id IS NULL))
);

CREATE INDEX idx_ledger_settlements_kind_status ON ledger_settlements (kind, status, created_at DESC);
CREATE INDEX idx_ledger_settlement_items_settlement ON ledger_settlement_items (settlement_id);
CREATE INDEX idx_ledger_settlement_items_order ON ledger_settlement_items (order_id) WHERE order_id IS NOT NULL;

COMMENT ON TABLE ledger_settlements IS 'Phiếu tất toán Gateway Clearing / Shipping Payable / Carrier Claim (policy 9.4)';

-- Sự kiện sổ cái mới
ALTER TABLE financial_ledger DROP CONSTRAINT ck_financial_ledger_event_type;
ALTER TABLE financial_ledger ADD CONSTRAINT ck_financial_ledger_event_type CHECK (event_type IN (
    'ESCROW_IN', 'COMMISSION', 'PLATFORM_VOUCHER', 'FREESHIP_COST', 'COIN_COST', 'ESCROW_RELEASE', 'PAYOUT_ACCRUE',
    'PAYOUT_SETTLE', 'REFUND', 'GATEWAY_FEE', 'SETTLEMENT'));

-- Tiền ra "TRST{id}" (trả hãng) và tiền vào gắn phiếu tất toán
ALTER TABLE bank_transactions DROP CONSTRAINT ck_bank_transactions_matched_type;
ALTER TABLE bank_transactions ADD CONSTRAINT ck_bank_transactions_matched_type
    CHECK (matched_type IN ('PAYMENT', 'COD_REMITTANCE', 'REFUND', 'WITHDRAWAL', 'CUSTOMER_REFUND', 'SETTLEMENT'));

-- Nhật ký tất toán và chấp nhận mất khoản đòi hãng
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
    'PARCEL_LOST_CONFIRMED', 'PARCEL_LOST_DISMISSED',
    'SETTLEMENT_POSTED', 'SETTLEMENT_CANCELLED', 'CARRIER_CLAIM_WRITTEN_OFF'
));
