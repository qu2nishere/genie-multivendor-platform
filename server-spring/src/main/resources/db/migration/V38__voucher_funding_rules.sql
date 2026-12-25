-- Luật tài trợ voucher (policy 2.2 mục 3, 5.2, 5.3; plan 2026-12-22 P02.05).
-- Chỉ đổi cấu hình voucher, không đụng order_discounts / voucher_usages nên đơn cũ giữ nguyên số tiền.

-- Shop không còn voucher freeship: tắt mã đang bật (vẫn đọc được trong Kho và đơn cũ).
UPDATE vouchers SET is_active = FALSE, version = version + 1
 WHERE type = 'SHOP' AND discount_type = 'FREESHIP' AND is_active = TRUE;

-- Bỏ đồng tài trợ: sàn vẫn luôn chịu 100% từ trước, nay ghi đúng như vậy.
UPDATE vouchers SET sponsor_type = 'PLATFORM', platform_share_percent = NULL, version = version + 1
 WHERE sponsor_type = 'CO_SPONSOR';

-- Voucher freeship của sàn không có mức giảm tối đa: tắt để Admin tạo lại, không tự đặt trần thay.
UPDATE vouchers SET is_active = FALSE, version = version + 1
 WHERE type = 'FREESHIP' AND COALESCE(max_discount_cap, 0) <= 0 AND is_active = TRUE;
