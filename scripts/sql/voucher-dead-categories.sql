-- Voucher đang chạy hoặc sắp chạy mà phần ngành áp dụng bị loại trừ hết (policy 4.2; plan 2026-12-23 rà soát F02.06).
-- CHỈ ĐỌC. Từ 2026-12-23 backend không cho lưu voucher như vậy nữa; câu này tìm voucher tạo trước đó để tắt hoặc nhân bản lại.
--   psql "$DATABASE_URL" -f scripts/sql/voucher-dead-categories.sql
WITH RECURSIVE up(voucher_id, chosen_id, id, parent_id) AS (
    SELECT vc.voucher_id, vc.category_id, c.id, c.parent_id
    FROM voucher_categories vc JOIN categories c ON c.id = vc.category_id
    UNION ALL
    SELECT up.voucher_id, up.chosen_id, p.id, p.parent_id FROM categories p JOIN up ON p.id = up.parent_id)
SELECT v.id, v.code, v.type, v.vendor_id, v.valid_to,
       string_agg(DISTINCT chosen.name, ', ') AS nganh_khong_con_tac_dung,
       string_agg(DISTINCT ex.name, ', ')     AS bi_loai_boi,
       (SELECT count(*) FROM voucher_categories a WHERE a.voucher_id = v.id) AS tong_so_nganh_ap_dung
FROM vouchers v
JOIN up ON up.voucher_id = v.id
JOIN voucher_excluded_categories ve ON ve.voucher_id = v.id AND ve.category_id = up.id
JOIN categories chosen ON chosen.id = up.chosen_id
JOIN categories ex ON ex.id = ve.category_id
WHERE v.scope = 'CATEGORY' AND v.is_active AND v.valid_to > now()
GROUP BY v.id
ORDER BY v.id;
