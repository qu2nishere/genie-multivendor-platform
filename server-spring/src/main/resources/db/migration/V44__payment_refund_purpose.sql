-- Lệnh hoàn khoản khách trả trùng / trả sau khi phiên đã hủy (plan sửa sổ cái L05.01; policy 9.4; ENTITY 6.2).
-- Trước bản này các khoản đó chỉ ghi Có CUSTOMER_REFUND_PAYABLE và báo Admin hoàn tay — không có lệnh, tài khoản không về 0.
ALTER TABLE payment_refunds
    ALTER COLUMN refund_request_id DROP NOT NULL,
    ADD COLUMN purpose                       VARCHAR(30) NOT NULL DEFAULT 'REFUND_REQUEST',
    ADD COLUMN source_payment_transaction_id BIGINT NULL REFERENCES payment_transactions (id),
    ADD COLUMN customer_id                   BIGINT NULL REFERENCES users (id),
    ADD COLUMN payout_account_encrypted      TEXT NULL,
    ADD COLUMN payout_account_masked         VARCHAR(64) NULL,
    ADD COLUMN auto_execute                  BOOLEAN NOT NULL DEFAULT TRUE,
    ADD CONSTRAINT ck_payment_refunds_purpose CHECK (purpose IN ('REFUND_REQUEST', 'DUPLICATE_PAYMENT', 'LATE_PAYMENT')),
    -- chỉ lệnh theo yêu cầu trả hàng có refund_request_id; lệnh trả trùng / trả trễ gắn giao dịch nguồn
    ADD CONSTRAINT ck_payment_refunds_purpose_ref CHECK (
        (purpose = 'REFUND_REQUEST' AND refund_request_id IS NOT NULL)
        OR (purpose <> 'REFUND_REQUEST' AND refund_request_id IS NULL AND source_payment_transaction_id IS NOT NULL));

COMMENT ON COLUMN payment_refunds.purpose IS 'REFUND_REQUEST | DUPLICATE_PAYMENT | LATE_PAYMENT (V44)';
COMMENT ON COLUMN payment_refunds.auto_execute IS 'false: lệnh tạo cho dữ liệu cũ — có thể đã hoàn tay ngoài hệ thống, nhân viên bấm mới chạy';

-- Mỗi giao dịch trả trùng / trả trễ tối đa một lệnh hoàn
CREATE UNIQUE INDEX uk_payment_refunds_source_tx ON payment_refunds (source_payment_transaction_id)
    WHERE source_payment_transaction_id IS NOT NULL;
CREATE INDEX idx_payment_refunds_purpose ON payment_refunds (purpose, status) WHERE purpose <> 'REFUND_REQUEST';

-- Lệnh chờ xử lý tay cho các khoản CUSTOMER_REFUND_PAYABLE đã ghi trước bản này (S7): không tự gọi cổng (auto_execute =
-- false) vì nhân viên có thể đã hoàn tay ngoài hệ thống. Tham chiếu sổ cái = mã giao dịch "TR{id}".
INSERT INTO payment_refunds (payment_transaction_id, source_payment_transaction_id, customer_id, refund_request_id, amount,
                             status, method, purpose, auto_execute, attempts, created_at)
SELECT pt.id,
       pt.id,
       cs.user_id,
       NULL,
       owed.amount,
       'PENDING',
       CASE WHEN pt.payment_method = 'VNPAY' THEN 'VNPAY_API' ELSE 'MANUAL_TRANSFER' END,
       CASE WHEN EXISTS (SELECT 1 FROM orders o WHERE o.checkout_session_id = pt.checkout_session_id
                                                AND o.status IN ('CANCELLED', 'AUTO_CANCELLED'))
                 AND NOT EXISTS (SELECT 1 FROM payment_transactions p2
                                 WHERE p2.checkout_session_id = pt.checkout_session_id AND p2.id <> pt.id
                                   AND p2.status IN ('SUCCESS', 'PARTIALLY_REFUNDED', 'REFUNDED'))
            THEN 'LATE_PAYMENT' ELSE 'DUPLICATE_PAYMENT' END,
       FALSE,
       0,
       owed.first_at
FROM (SELECT reference_id, sum(credit) - sum(debit) AS amount, min(created_at) AS first_at
      FROM financial_ledger WHERE account = 'CUSTOMER_REFUND_PAYABLE'
      GROUP BY reference_id HAVING sum(credit) - sum(debit) > 0) owed
JOIN payment_transactions pt ON 'TR' || pt.id = owed.reference_id
LEFT JOIN checkout_sessions cs ON cs.id = pt.checkout_session_id
WHERE NOT EXISTS (SELECT 1 FROM payment_refunds pr WHERE pr.source_payment_transaction_id = pt.id);

-- Tiền ra "TRDP{id}" khớp lệnh hoàn trả trùng / trả trễ
ALTER TABLE bank_transactions DROP CONSTRAINT ck_bank_transactions_matched_type;
ALTER TABLE bank_transactions ADD CONSTRAINT ck_bank_transactions_matched_type
    CHECK (matched_type IN ('PAYMENT', 'COD_REMITTANCE', 'REFUND', 'WITHDRAWAL', 'CUSTOMER_REFUND'));
