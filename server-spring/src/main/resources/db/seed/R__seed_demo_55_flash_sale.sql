-- Dữ liệu mẫu 55 — Flash Sale (plan C6 X10.01; UC-PRO-05, UC-PRO-06). SQL thuần, chạy lại được, tra quan hệ bằng khóa tự nhiên.
-- 1) "Flash Sale demo — Khung giờ vàng": SCHEDULED, mở sau 10 phút kể từ lúc nạp seed, kéo dài 2 giờ; 3 biến thể của TechZone
--    (mai.tran@gmail.com) đã duyệt, giá Flash = 80% giá bán, tối đa 10 suất. Cron 1 phút sẽ tự mở / đóng.
--    Nạp lại khi chiến dịch đã qua → dời giờ về "sau 10 phút" và trả về SCHEDULED để demo lại.
-- 2) "Flash Sale demo — Mở đăng ký": DRAFT, bắt đầu sau 3 ngày, hạn đăng ký sau 2 ngày — để shop đăng ký / Admin duyệt.

INSERT INTO flash_sale_campaigns (vendor_id, title, starts_at, ends_at, max_products, status, created_at,
                                  registration_deadline, max_items_per_shop)
SELECT NULL, c.title, now() + make_interval(mins => c.start_in), now() + make_interval(mins => c.start_in + c.length),
       1000, c.status, now(), (now() AT TIME ZONE 'Asia/Ho_Chi_Minh')::date + c.deadline_in, 20
FROM (VALUES
    ('Flash Sale demo — Khung giờ vàng', 10,   120, 'SCHEDULED', 0),
    ('Flash Sale demo — Mở đăng ký',     4320, 120, 'DRAFT',     2)
) AS c(title, start_in, length, status, deadline_in)
WHERE NOT EXISTS (SELECT 1 FROM flash_sale_campaigns x WHERE x.title = c.title AND x.vendor_id IS NULL);

-- Chiến dịch demo đã chạy xong ở lần nạp trước → dời lịch để demo lại
UPDATE flash_sale_campaigns
SET starts_at = now() + interval '10 minutes', ends_at = now() + interval '130 minutes', status = 'SCHEDULED',
    registration_deadline = (now() AT TIME ZONE 'Asia/Ho_Chi_Minh')::date
WHERE vendor_id IS NULL AND title = 'Flash Sale demo — Khung giờ vàng' AND (status = 'ENDED' OR ends_at < now());

INSERT INTO flash_sale_items (campaign_id, product_id, product_variant_id, vendor_id, flash_price, flash_stock,
                              reserved_count, sold_count, status, version, review_note)
SELECT c.id, v.product_id, v.id, v.vendor_id, floor(v.price * 0.80), LEAST(10, v.stock_count - v.reserved_count), 0, 0,
       'APPROVED', 0, 'Dữ liệu mẫu — đã duyệt'
FROM flash_sale_campaigns c
JOIN LATERAL (
    SELECT pv.id, pv.product_id, pv.price, pv.stock_count, pv.reserved_count, p.vendor_id
    FROM product_variants pv
    JOIN products p ON p.id = pv.product_id
    JOIN users u ON u.id = p.vendor_id
    WHERE u.email = 'mai.tran@gmail.com' AND p.status = 'PUBLISHED' AND pv.deleted_at IS NULL
      AND pv.stock_count - pv.reserved_count > 0
    ORDER BY p.id, pv.id
    LIMIT 3
) v ON TRUE
WHERE c.vendor_id IS NULL AND c.title = 'Flash Sale demo — Khung giờ vàng'
ON CONFLICT (campaign_id, product_variant_id) DO NOTHING;
