-- Liệt kê đơn đã đóng ký quỹ mà sổ cái ghi nợ hãng (SHIPPING_PAYABLE) khác tổng phí vận đơn (policy 10.3; plan
-- 2026-12-22 P06.06). CHỈ ĐỌC — không sửa sổ cũ. Đơn nào cần sửa thì ghi bút toán điều chỉnh có người duyệt.
-- Chạy: psql "$DATABASE_URL" -f scripts/sql/kiem-tra-so-phi-ship.sql
-- Cột chenh_lech: dương = sổ ghi thiếu (sàn thật ra lỗ thêm), âm = sổ ghi thừa (thường là đơn hủy trước khi giao).
BEGIN TRANSACTION READ ONLY;

WITH phi_hang AS (
    SELECT s.order_id,
           sum(s.shipping_fee_actual
               * CASE WHEN s.direction = 'OUTBOUND' AND s.status = 'RETURNED' THEN 2 ELSE 1 END) AS tong_phi,
           bool_or(coalesce(s.shipping_fee_actual, 0) = 0) AS thieu_phi_that
    FROM shipment_trackings s
    WHERE NOT (s.direction = 'RETURN' AND s.status = 'AWAITING_PICKUP')
    GROUP BY s.order_id
), so_cai AS (
    SELECT order_id, sum(credit - debit) AS da_ghi
    FROM financial_ledger WHERE account = 'SHIPPING_PAYABLE' AND order_id IS NOT NULL
    GROUP BY order_id
)
SELECT o.order_code, o.status, o.payment_method, e.status AS ky_quy,
       coalesce(p.tong_phi, 0) AS tong_phi_hang, coalesce(l.da_ghi, 0) AS da_ghi_so,
       coalesce(p.tong_phi, 0) - coalesce(l.da_ghi, 0) AS chenh_lech
FROM escrow_ledgers e
JOIN orders o ON o.id = e.order_id
LEFT JOIN phi_hang p ON p.order_id = e.order_id
LEFT JOIN so_cai l ON l.order_id = e.order_id
WHERE e.status IN ('RELEASED', 'REFUNDED')
  AND NOT coalesce(p.thieu_phi_that, FALSE)          -- vận đơn không có phí thật: không đối chiếu được
  AND coalesce(p.tong_phi, 0) <> coalesce(l.da_ghi, 0)
ORDER BY abs(coalesce(p.tong_phi, 0) - coalesce(l.da_ghi, 0)) DESC, o.id;

COMMIT;
