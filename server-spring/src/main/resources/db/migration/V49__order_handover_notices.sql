-- Mốc đã nhắc shop trễ bàn giao (policy 10.7; plan 2026-12-24 SL07). Tự hủy chỉ khi cảnh báo cuối đã gửi đủ 24 giờ.
ALTER TABLE orders
    ADD COLUMN handover_reminded_at     TIMESTAMPTZ,
    ADD COLUMN handover_final_notice_at TIMESTAMPTZ;

COMMENT ON COLUMN orders.shipping_expected_at IS 'Hạn shop bàn giao kiện cho đơn vị vận chuyển (policy 10.7)';
