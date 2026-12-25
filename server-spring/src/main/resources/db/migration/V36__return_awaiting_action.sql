-- Hàng bị hãng hoàn về shop không còn hoàn tiền ngay (plan 2026-12-18 hoàn hàng chờ xử lý): đơn dừng ở
-- RETURNED_AWAITING_ACTION tối đa 48 giờ để shop giao lại (vận đơn chiều đi mới) hoặc xác nhận hoàn tiền; khách cũng có
-- thể chọn hủy và hoàn tiền; hết hạn → hệ thống tự hoàn tiền.

ALTER TABLE orders DROP CONSTRAINT ck_orders_status;
ALTER TABLE orders ADD CONSTRAINT ck_orders_status CHECK (status IN ('PENDING_PAYMENT', 'PAID', 'CONFIRMED', 'PREPARING',
    'READY_FOR_PICKUP', 'DELIVERING', 'DELIVERED', 'DELIVERY_FAILED', 'RETURNING', 'RETURNED_AWAITING_ACTION',
    'RETURNED_TO_VENDOR', 'COMPLETED', 'RETURN_REQUESTED', 'RETURN_APPROVED', 'RETURN_REJECTED', 'PARTIALLY_REFUNDED',
    'REFUNDED', 'CANCELLED', 'CANCELLED_BY_VENDOR', 'AUTO_CANCELLED'));

ALTER TABLE orders ADD COLUMN return_decision_due_at TIMESTAMPTZ;   -- hạn shop / khách xử lý hàng hoàn về (NULL ngoài RETURNED_AWAITING_ACTION)

-- Job tự hoàn tiền khi quá hạn
CREATE INDEX ix_orders_return_decision_due ON orders (return_decision_due_at) WHERE status = 'RETURNED_AWAITING_ACTION';

-- Giao lại = vận đơn chiều đi mới: mỗi đơn chỉ một vận đơn chiều đi CHƯA hoàn về (vận đơn đã RETURNED giữ làm lịch sử)
DROP INDEX uq_shipment_outbound;
CREATE UNIQUE INDEX uq_shipment_outbound ON shipment_trackings (order_id) WHERE direction = 'OUTBOUND' AND status <> 'RETURNED';
