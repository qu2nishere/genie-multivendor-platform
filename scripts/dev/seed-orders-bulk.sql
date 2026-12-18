-- Dựng 10.000 đơn giả để đo EXPLAIN ANALYZE các câu báo cáo C10 (plan 2026-11-28 C10 D10) — CHỈ máy dev.
-- KHÔNG đưa vào db/seed. Chạy lại được: xóa đơn cũ có mã 'TR-BULK-%' trước khi dựng.
--   docker exec -i genie-local-postgres-1 psql -U genie -d genie < scripts/dev/seed-orders-bulk.sql
-- Rải đều 365 ngày gần nhất, trên mọi shop có sản phẩm; ~70 % đã giao (có ký quỹ), còn lại đang chạy / hủy.
-- Kèm lượt xem gộp ngày (product_view_stats) và yêu cầu trả hàng chờ shop (1/3 đơn giao trong 7 ngày gần nhất).

BEGIN;

DELETE FROM refund_requests WHERE order_id IN (SELECT id FROM orders WHERE order_code LIKE 'TR-BULK-%');
DELETE FROM escrow_ledgers WHERE order_id IN (SELECT id FROM orders WHERE order_code LIKE 'TR-BULK-%');
DELETE FROM order_items WHERE order_id IN (SELECT id FROM orders WHERE order_code LIKE 'TR-BULK-%');
DELETE FROM orders WHERE order_code LIKE 'TR-BULK-%';

CREATE TEMP TABLE bulk_variants AS
SELECT pv.id AS variant_id, p.vendor_id, pv.price, row_number() OVER () AS rn
FROM product_variants pv JOIN products p ON p.id = pv.product_id
WHERE pv.deleted_at IS NULL AND p.status = 'PUBLISHED';

CREATE TEMP TABLE bulk_customers AS
SELECT id, row_number() OVER () AS rn FROM users WHERE role IN ('CUSTOMER', 'VENDOR');   -- máy dev có thể chưa có người mua

CREATE TEMP TABLE bulk_orders AS
SELECT g AS n,
       (SELECT variant_id FROM bulk_variants WHERE rn = 1 + (g * 7919) % (SELECT count(*) FROM bulk_variants)) AS variant_id,
       (SELECT id FROM bulk_customers WHERE rn = 1 + (g * 104729) % (SELECT count(*) FROM bulk_customers)) AS customer_id,
       now() - make_interval(secs => (g * 3153.6)::int) AS placed_at,                     -- rải đều 365 ngày
       CASE WHEN g % 10 < 7 THEN 'DONE' WHEN g % 10 < 9 THEN 'RUNNING' ELSE 'CANCELLED' END AS kind,
       CASE WHEN g % 4 = 0 THEN 'COD' ELSE 'VNPAY' END AS method,
       1 + g % 3 AS qty
FROM generate_series(1, 10000) g;

INSERT INTO orders (order_code, customer_id, vendor_id, shipping_address_snapshot_json, sub_total, shipping_fee,
                    discount_amount, grand_total, payment_method, payment_status, funding_status, payment_confirmed_at,
                    confirmed_at, delivered_at, completed_at, cancelled_at, status, created_at, updated_at)
SELECT 'TR-BULK-' || lpad(b.n::text, 6, '0'), b.customer_id, v.vendor_id, '{}'::jsonb, v.price * b.qty, 30000, 0,
       v.price * b.qty + 30000, b.method,
       CASE WHEN b.method = 'COD' THEN 'PENDING' ELSE 'SUCCESS' END, 'UNFUNDED',
       CASE WHEN b.method = 'COD' THEN NULL ELSE b.placed_at + interval '2 minutes' END,
       b.placed_at + interval '1 hour',
       CASE WHEN b.kind = 'DONE' THEN b.placed_at + interval '3 days' END,
       CASE WHEN b.kind = 'DONE' AND b.n % 2 = 0 THEN b.placed_at + interval '10 days' END,
       CASE WHEN b.kind = 'CANCELLED' THEN b.placed_at + interval '2 hours' END,
       CASE b.kind WHEN 'DONE' THEN (CASE WHEN b.n % 2 = 0 THEN 'COMPLETED' ELSE 'DELIVERED' END)
                   WHEN 'RUNNING' THEN (CASE WHEN b.n % 3 = 0 THEN 'PREPARING' ELSE 'DELIVERING' END)
                   ELSE 'CANCELLED' END,
       b.placed_at, b.placed_at
FROM bulk_orders b JOIN bulk_variants v ON v.variant_id = b.variant_id;

INSERT INTO order_items (order_id, product_variant_id, product_name_snapshot, sku_snapshot, quantity, unit_price, line_total,
                         shop_discount, gross_amount, commission_rate, commission_amount, vendor_receivable)
SELECT o.id, b.variant_id, 'Sản phẩm đo hiệu năng', 'BULK', b.qty, v.price, v.price * b.qty, 0, v.price * b.qty, 0.0500,
       round(v.price * b.qty * 0.05), v.price * b.qty - round(v.price * b.qty * 0.05)
FROM orders o
JOIN bulk_orders b ON o.order_code = 'TR-BULK-' || lpad(b.n::text, 6, '0')
JOIN bulk_variants v ON v.variant_id = b.variant_id;

INSERT INTO escrow_ledgers (order_id, vendor_id, gross_amount, commission_fee, platform_shipping_fee, shop_shipping_subsidy,
                            net_amount, status, released_at, created_at)
SELECT o.id, o.vendor_id, o.sub_total, round(o.sub_total * 0.05), 0, 0, o.sub_total - round(o.sub_total * 0.05),
       CASE WHEN o.completed_at IS NOT NULL THEN 'RELEASED' ELSE 'HELD' END, o.completed_at, o.created_at
FROM orders o WHERE o.order_code LIKE 'TR-BULK-%' AND o.delivered_at IS NOT NULL;

INSERT INTO refund_requests (order_id, requested_by_user_id, refund_amount, request_type, status, requested_at,
                             shop_response_due_at, updated_at)
SELECT o.id, o.customer_id, o.sub_total, 'REFUND_ONLY', 'REQUESTED', o.delivered_at + interval '1 day',
       o.delivered_at + interval '3 days', now()
FROM orders o WHERE o.order_code LIKE 'TR-BULK-%' AND o.delivered_at > now() - interval '7 days' AND o.id % 3 = 0;

INSERT INTO product_view_stats (product_id, vendor_id, stat_date, source, view_count, unique_visitor_count, add_to_cart_count)
SELECT p.id, p.vendor_id, d::date, 'SEARCH', 20 + (p.id + extract(doy FROM d)::int) % 50, 10, 0
FROM products p CROSS JOIN generate_series(current_date - 364, current_date, interval '1 day') d
WHERE p.status = 'PUBLISHED'
ON CONFLICT (product_id, stat_date, source) DO NOTHING;

COMMIT;

ANALYZE orders; ANALYZE order_items; ANALYZE escrow_ledgers; ANALYZE refund_requests; ANALYZE product_view_stats;

SELECT count(*) AS bulk_orders FROM orders WHERE order_code LIKE 'TR-BULK-%';
