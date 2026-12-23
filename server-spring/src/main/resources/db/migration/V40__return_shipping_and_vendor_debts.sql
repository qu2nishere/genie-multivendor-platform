-- Phí ship khi trả hàng do bên có lỗi chịu, nợ của shop (policy 11.4; plan 2026-12-22 P07.01; ENTITY.md 6.3, 6.9, 8.1).

-- ===== refund_requests — ai có lỗi, shop bị thu bao nhiêu tiền ship =====
ALTER TABLE refund_requests
    ADD COLUMN at_fault_party           VARCHAR(20),                       -- chụp lúc duyệt; NULL = chưa duyệt / yêu cầu hệ thống
    ADD COLUMN return_shipping_fee      NUMERIC(19, 2) NOT NULL DEFAULT 0, -- phí chiều về thu của shop
    ADD COLUMN outbound_shipping_charge NUMERIC(19, 2) NOT NULL DEFAULT 0, -- phí chiều đi thu của shop (chỉ khi trả hết đơn)
    ADD CONSTRAINT ck_refund_requests_at_fault_party CHECK (at_fault_party IN ('VENDOR', 'CARRIER')),
    ADD CONSTRAINT ck_refund_requests_shipping_charge CHECK (return_shipping_fee >= 0 AND outbound_shipping_charge >= 0);

-- Lý do lỗi hãng mà shop im lặng 48 giờ: hệ thống chuyển sàn xác nhận
ALTER TABLE refund_requests DROP CONSTRAINT ck_refund_requests_escalated_by;
ALTER TABLE refund_requests
    ADD CONSTRAINT ck_refund_requests_escalated_by CHECK (escalated_by IN ('CUSTOMER', 'VENDOR', 'SYSTEM'));

-- ===== escrow_ledgers — tiền ship trả hàng shop phải chịu, thu khi ký quỹ đóng =====
ALTER TABLE escrow_ledgers
    ADD COLUMN return_shipping_charge NUMERIC(19, 2) NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_escrow_ledgers_return_shipping_charge CHECK (return_shipping_charge >= 0);

-- ===== vendor_debts — phần ký quỹ và ví không đủ trả, trừ vào các lần giải ngân sau =====
CREATE TABLE vendor_debts (
    id BIGINT GENERATED ALWAYS AS IDENTITY NOT NULL,
    vendor_id BIGINT NOT NULL,
    order_id BIGINT NOT NULL,
    amount NUMERIC(19,2) NOT NULL,
    remaining NUMERIC(19,2) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    settled_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_vendor_debts PRIMARY KEY (id),
    CONSTRAINT uk_vendor_debts_order UNIQUE (order_id),        -- ký quỹ của đơn chỉ đóng một lần
    CONSTRAINT fk_vendor_debts_users FOREIGN KEY (vendor_id) REFERENCES users(id),
    CONSTRAINT fk_vendor_debts_orders FOREIGN KEY (order_id) REFERENCES orders(id),
    CONSTRAINT ck_vendor_debts_amount CHECK (amount > 0 AND remaining >= 0 AND remaining <= amount),
    CONSTRAINT ck_vendor_debts_status CHECK ((status = 'OPEN' AND remaining > 0) OR (status = 'SETTLED' AND remaining = 0))
);
CREATE INDEX idx_vendor_debts_open ON vendor_debts (vendor_id, id) WHERE status = 'OPEN';

-- ===== wallet_transactions — hai loại trừ ví mới =====
ALTER TABLE wallet_transactions DROP CONSTRAINT ck_wallet_transactions_type;
ALTER TABLE wallet_transactions
    ADD CONSTRAINT ck_wallet_transactions_type CHECK (type IN ('CREDIT_ESCROW_RELEASE', 'DEBIT_REFUND', 'DEBIT_WITHDRAWAL',
        'CREDIT_ADJUSTMENT', 'DEBIT_ADJUSTMENT', 'DEBIT_RETURN_SHIPPING', 'DEBIT_DEBT_REPAYMENT'));
