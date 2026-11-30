-- Plan C5 (UC-ORD-09, 10, 11, 12 — plan/2026-11-30/c5.md Q2): lưu lý do / người / giờ hủy đơn, mốc shop xác nhận và
-- bàn giao vận chuyển (C4 ghi, C5 đọc cho dòng thời gian), trạng thái phiên checkout CANCELLED (hủy nhóm đơn — API 6.13).
-- Số migration tạm theo thứ tự merge (README 2026-11-28 mục 5) — C4 không thêm lại các cột này.

ALTER TABLE orders
    ADD COLUMN cancel_reason       VARCHAR(30),    -- mã lý do hủy: khách theo API_SPEC 16.4; shop / hệ thống theo mã của bên hủy
    ADD COLUMN cancel_note         VARCHAR(500),   -- ghi chú kèm lý do (bắt buộc khi khách chọn OTHER)
    ADD COLUMN cancelled_by        VARCHAR(20),    -- CUSTOMER | VENDOR | SYSTEM
    ADD COLUMN cancelled_at        TIMESTAMPTZ,    -- thời điểm hủy
    ADD COLUMN confirmed_at        TIMESTAMPTZ,    -- shop xác nhận đơn (UC-LOG-16)
    ADD COLUMN ready_for_pickup_at TIMESTAMPTZ;    -- đã bàn giao / chờ ĐVVC lấy hàng (UC-LOG-02)

ALTER TABLE orders ADD CONSTRAINT ck_orders_cancelled_by CHECK (cancelled_by IN ('CUSTOMER', 'VENDOR', 'SYSTEM'));

-- Đơn tự hủy trước migration này: ghi lại người hủy / lý do như sweeper UC-ORD-08 làm từ nay
UPDATE orders SET cancelled_by = 'SYSTEM', cancel_reason = 'PAYMENT_TIMEOUT', cancelled_at = updated_at
WHERE status = 'AUTO_CANCELLED' AND cancelled_at IS NULL;

ALTER TABLE checkout_sessions DROP CONSTRAINT ck_checkout_sessions_status;
ALTER TABLE checkout_sessions ADD CONSTRAINT ck_checkout_sessions_status
    CHECK (status IN ('INITIATED', 'PAYMENT_PENDING', 'COMPLETED', 'FAILED', 'EXPIRED', 'CANCELLED'));

-- UC-ORD-09: đếm đơn theo nhóm trạng thái của một khách (summary.counts)
CREATE INDEX idx_orders_customer_status ON orders (customer_id, status);
-- UC-ORD-12: đơn COD đã đối soát chờ tự hoàn tất (bổ sung idx_orders_delivered chỉ phủ DELIVERED)
CREATE INDEX idx_orders_cod_paid_delivered ON orders (delivered_at) WHERE status = 'PAID' AND delivered_at IS NOT NULL;
