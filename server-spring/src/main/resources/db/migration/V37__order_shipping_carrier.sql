-- Lưu đơn vị vận chuyển khách hàng chọn tại bước thanh toán (UC-ORD-06 / UC-LOG-02).
-- NULL đối với đơn cũ tạo trước migration (lúc bàn giao fallback về hãng đề xuất).
ALTER TABLE orders
    ADD COLUMN IF NOT EXISTS shipping_carrier VARCHAR(30);
