-- V28 — chuỗi C3 Thanh toán & ký quỹ (UC-PAY-01, 03, 05, 06, 07; plan plan/2026-11-28/server-spring/plan_thanh_toan_ky_quy_c3.md
-- E02.01; ENTITY 6.1, 6.7 f), 6.9). Số tạm — đổi theo thứ tự merge (README ngày mục 5).
-- payment_transactions đã có checkout_session_id + phép XOR với order_id + UNIQUE gateway_transaction_id từ V6 (D1).

-- (a) Trang kết quả của web mà Return URL VNPay chuyển hướng về (chỉ origin của sàn — kiểm ở service)
ALTER TABLE payment_transactions ADD COLUMN return_url VARCHAR(500);
-- Giao dịch mới nhất của một phiên (6.11, thanh toán lại 6.12)
CREATE INDEX idx_payment_transactions_session ON payment_transactions (checkout_session_id, id DESC)
    WHERE checkout_session_id IS NOT NULL;

-- (b) Sổ giao dịch ngân hàng — mỗi webhook SePay một dòng, ghi TRƯỚC khi khớp (D8; dùng chung C3 / C4 / C8 / C9)
CREATE TABLE bank_transactions (
    id BIGINT GENERATED ALWAYS AS IDENTITY NOT NULL,
    sepay_id BIGINT NOT NULL,
    transfer_type VARCHAR(3) NOT NULL,
    amount NUMERIC(19,2) NOT NULL,
    content VARCHAR(1000),
    code VARCHAR(100),
    reference_code VARCHAR(100),
    account_number VARCHAR(50),
    gateway VARCHAR(100),
    transaction_date TIMESTAMPTZ,
    matched_type VARCHAR(30),
    matched_id BIGINT,
    status VARCHAR(20) NOT NULL,
    note VARCHAR(500),
    raw_json jsonb,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_bank_transactions PRIMARY KEY (id),
    CONSTRAINT uk_bank_transactions_sepay UNIQUE (sepay_id),
    CONSTRAINT ck_bank_transactions_transfer_type CHECK (transfer_type IN ('IN', 'OUT')),
    CONSTRAINT ck_bank_transactions_status CHECK (status IN ('MATCHED', 'UNMATCHED', 'IGNORED')),
    CONSTRAINT ck_bank_transactions_matched_type CHECK (matched_type IN ('PAYMENT', 'COD_REMITTANCE', 'REFUND', 'WITHDRAWAL'))
);
CREATE INDEX idx_bank_transactions_status_created ON bank_transactions (status, created_at DESC);

-- (c) Sổ cái chỉ ghi thêm (UC-PAY-06 ràng buộc; D14) — TLCN dùng một tài khoản CSDL nên chặn bằng trigger
CREATE FUNCTION financial_ledger_append_only() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    RAISE EXCEPTION 'financial_ledger chỉ ghi thêm (UC-PAY-06): % bị chặn — sai thì ghi bút toán đảo', TG_OP;
END;
$$;

CREATE TRIGGER trg_financial_ledger_append_only
    BEFORE UPDATE OR DELETE ON financial_ledger
    FOR EACH ROW EXECUTE FUNCTION financial_ledger_append_only();

-- Số dư lũy kế theo tài khoản (LedgerPoster đọc dòng cuối của tài khoản) + lọc theo tham chiếu (đối soát đêm)
CREATE INDEX idx_financial_ledger_account_seq ON financial_ledger (account, seq DESC);
CREATE INDEX idx_financial_ledger_reference ON financial_ledger (reference_id);
