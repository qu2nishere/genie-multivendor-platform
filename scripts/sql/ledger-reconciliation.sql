-- Đối soát sổ cái bằng tay — cùng các phép kiểm của LedgerReconciliationJob (plan sửa sổ cái L08.01).
-- Chạy từng khối trong psql / DBeaver; khối nào trả dòng là có chênh lệch cần điều tra. Không sửa dữ liệu ở đây:
-- sổ cái chỉ ghi thêm, sai thì ghi bút toán đảo qua ứng dụng.

-- 1. Ví khác sổ VENDOR_PAYABLE (theo shop)
SELECT w.vendor_id, w.balance, coalesce(l.p, 0) AS ledger
FROM vendor_wallets w
LEFT JOIN (SELECT vendor_id, sum(credit) - sum(debit) AS p FROM financial_ledger
           WHERE account = 'VENDOR_PAYABLE' AND vendor_id IS NOT NULL GROUP BY vendor_id) l ON l.vendor_id = w.vendor_id
WHERE w.balance <> coalesce(l.p, 0);

-- 2. Ký quỹ đã đóng nhưng ESCROW_LIABILITY của đơn chưa về 0
SELECT e.order_id, e.status, l.n AS escrow_left
FROM escrow_ledgers e
JOIN (SELECT order_id, sum(credit) - sum(debit) AS n FROM financial_ledger
      WHERE account = 'ESCROW_LIABILITY' AND order_id IS NOT NULL GROUP BY order_id) l ON l.order_id = e.order_id
WHERE e.status IN ('RELEASED', 'REFUNDED') AND l.n <> 0;

-- 3. Ký quỹ kẹt HELD của đơn đã kết thúc, quá hạn giải ngân hơn 1 ngày (bỏ qua đơn đang chờ hoàn tiền cho khách)
SELECT e.order_id, o.status, e.release_eligible_at, e.vendor_entitled_at
FROM escrow_ledgers e JOIN orders o ON o.id = e.order_id
WHERE e.status = 'HELD' AND o.status IN ('COMPLETED', 'REFUNDED', 'CANCELLED', 'RETURNED_TO_VENDOR')
  AND (e.release_eligible_at IS NULL OR e.release_eligible_at < now() - interval '1 day')
  AND NOT EXISTS (SELECT 1 FROM payment_refunds pr JOIN refund_requests rr ON rr.id = pr.refund_request_id
                  WHERE rr.order_id = e.order_id AND pr.status = 'PENDING');

-- 4. Tiền ra mang mã của sàn mà chưa khớp quá 1 giờ
SELECT id, sepay_id, amount, content, note, created_at FROM bank_transactions
WHERE transfer_type = 'OUT' AND status = 'UNMATCHED' AND created_at < now() - interval '1 hour';

-- 5. Lệnh hoàn còn chờ quá 3 ngày
SELECT id, purpose, method, amount, refund_request_id, created_at FROM payment_refunds
WHERE status = 'PENDING' AND created_at < now() - interval '3 days';

-- 6. Vận đơn LOST không có khoản đòi hãng
SELECT s.id, s.order_id, s.direction, s.tracking_code FROM shipment_trackings s
WHERE s.status = 'LOST' AND NOT EXISTS (SELECT 1 FROM carrier_claims c WHERE c.shipment_id = s.id);

-- 7. Khoản đòi hãng đang mở khác số dư CARRIER_CLAIM_RECEIVABLE
SELECT ledger, docs FROM (SELECT
       (SELECT coalesce(sum(debit) - sum(credit), 0) FROM financial_ledger WHERE account = 'CARRIER_CLAIM_RECEIVABLE') AS ledger,
       (SELECT coalesce(sum(greatest(advanced_amount - compensated_amount, 0)), 0) FROM carrier_claims WHERE status = 'OPEN') AS docs) t
WHERE ledger <> docs;

-- 8. Lệnh hoàn trả trùng / trả trễ còn chờ khác số dư CUSTOMER_REFUND_PAYABLE
SELECT ledger, docs FROM (SELECT
       (SELECT coalesce(sum(credit) - sum(debit), 0) FROM financial_ledger WHERE account = 'CUSTOMER_REFUND_PAYABLE') AS ledger,
       (SELECT coalesce(sum(amount), 0) FROM payment_refunds
        WHERE purpose <> 'REFUND_REQUEST' AND status IN ('PENDING', 'FAILED')) AS docs) t
WHERE ledger <> docs;
