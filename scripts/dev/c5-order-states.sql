-- Dựng trạng thái đơn cho kiểm thử C5 khi CHƯA có C4 (shop xác nhận / vận đơn / webhook / đối soát COD) — CHỈ máy dev.
-- KHÔNG đưa vào db/seed. Cách dùng (psql vào CSDL máy dev):  \set o <id đơn>   rồi chạy từng khối cần thiết.
-- Plan 2026-11-30 C5 mục 7.

-- (a) Shop xác nhận + chuẩn bị hàng (online đã PAID / COD chờ shop)
UPDATE orders SET status = 'PREPARING', confirmed_at = now() - interval '2 hours' WHERE id = :o;

-- (b) Bàn giao ĐVVC: vận đơn GHN + sự kiện lấy hàng, đơn đang giao
UPDATE orders SET status = 'DELIVERING', ready_for_pickup_at = now() - interval '90 minutes' WHERE id = :o;
INSERT INTO shipment_trackings (order_id, direction, tracking_code, carrier_type, status)
VALUES (:o, 'OUTBOUND', 'GHNDEV' || :o, 'GHN', 'IN_TRANSIT');
INSERT INTO shipment_events (shipment_id, event_status, location, occurred_at, description, received_at)
SELECT id, 'PICKED_UP', 'Kho GHN Q.1', now() - interval '1 hour', 'Đơn vị vận chuyển đã lấy hàng', now()
FROM shipment_trackings WHERE order_id = :o AND direction = 'OUTBOUND';

-- (c) Giao thành công (đổi interval '8 days' để thử tự hoàn tất); COD: ghi tiền mặt đã thu, chờ đối soát
UPDATE orders SET status = 'DELIVERED', delivered_at = now() - interval '1 day',
       payment_confirmed_at = CASE WHEN payment_method = 'COD' THEN now() - interval '1 day' ELSE payment_confirmed_at END,
       funding_status = CASE WHEN payment_method = 'COD' THEN 'PENDING' ELSE funding_status END
WHERE id = :o;
UPDATE escrow_ledgers SET release_eligible_at = (SELECT delivered_at FROM orders WHERE id = :o) + interval '7 days'
WHERE order_id = :o;
INSERT INTO shipment_events (shipment_id, event_status, location, occurred_at, description, received_at)
SELECT id, 'DELIVERED', 'Q.1, TP. HCM', now() - interval '1 day', 'Giao hàng thành công', now()
FROM shipment_trackings WHERE order_id = :o AND direction = 'OUTBOUND';

-- (d) Đối soát COD xong (thay UC-LOG-03): ký quỹ đủ tiền HELD, đơn PAID
--     (không phát OrderPaidEvent — muốn hoàn tất ngay thì bấm "Đã nhận hàng" hoặc chạy POST /dev/orders/auto-complete)
UPDATE escrow_ledgers SET status = 'HELD', cod_funded_amount = gross_amount, funded_at = now() WHERE order_id = :o;
UPDATE orders SET status = 'PAID', funding_status = 'FUNDED', funded_at = now() WHERE id = :o;

-- (e) Yêu cầu trả hàng đang mở (thay C8) — chặn "Đã nhận hàng" và tự hoàn tất
INSERT INTO refund_requests (order_id, requested_by_user_id, refund_amount, reason, request_type, status,
                             requested_at, shop_response_due_at, updated_at)
SELECT id, customer_id, 1000, 'DAMAGED_IN_TRANSIT', 'REFUND_ONLY', 'REQUESTED', now(), now() + interval '48 hours', now()
FROM orders WHERE id = :o;
