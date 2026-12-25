-- Tên biến thể chụp lúc đặt hàng (plan 2026-12-23 quét toàn diện N04). Trước đây shop chỉ thấy mã SKU, còn khách thấy tên hiện tại
-- của biến thể nên shop đổi tên là đơn cũ đổi theo.
ALTER TABLE order_items ADD COLUMN variant_name_snapshot VARCHAR(255);

-- Đơn cũ: lấy tên hiện tại; biến thể không đặt tên thì ghép giá trị thuộc tính như VariantFacade.
UPDATE order_items i
SET variant_name_snapshot = left(COALESCE(NULLIF(btrim(v.variant_name), ''),
        (SELECT string_agg(e.value, ' / ') FROM jsonb_each_text(v.attributes_json) e)), 255)
FROM product_variants v
WHERE v.id = i.product_variant_id;
