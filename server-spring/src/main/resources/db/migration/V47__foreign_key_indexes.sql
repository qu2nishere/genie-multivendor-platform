-- Chỉ mục cho khóa ngoại (plan 2026-12-23 quét toàn diện N03). PostgreSQL không tự tạo chỉ mục cho cột khóa ngoại nên các câu
-- "dòng hàng của đơn", "ảnh của sản phẩm", "bút toán của đơn"… đang quét cả bảng. Cột cho phép trống dùng chỉ mục một phần.
-- Khóa ngoại cố ý không có chỉ mục (chỉ để tra cứu): danh sách kèm lý do ở ForeignKeyIndexIT.

-- Đơn hàng và giữ hàng
CREATE INDEX idx_order_items_order ON order_items (order_id);
CREATE INDEX idx_order_items_product_variant ON order_items (product_variant_id);
CREATE INDEX idx_orders_checkout_session ON orders (checkout_session_id) WHERE checkout_session_id IS NOT NULL;
CREATE INDEX idx_checkout_sessions_user ON checkout_sessions (user_id);
CREATE INDEX idx_stock_reservations_order ON stock_reservations (order_id);
CREATE INDEX idx_stock_reservations_product_variant ON stock_reservations (product_variant_id);
CREATE INDEX idx_cart_items_product_variant ON cart_items (product_variant_id);
CREATE INDEX idx_order_discounts_voucher ON order_discounts (voucher_id) WHERE voucher_id IS NOT NULL;

-- Tiền
CREATE INDEX idx_financial_ledger_order ON financial_ledger (order_id) WHERE order_id IS NOT NULL;
CREATE INDEX idx_financial_ledger_vendor ON financial_ledger (vendor_id) WHERE vendor_id IS NOT NULL;
CREATE INDEX idx_payment_transactions_order ON payment_transactions (order_id) WHERE order_id IS NOT NULL;
CREATE INDEX idx_payment_refunds_payment_transaction ON payment_refunds (payment_transaction_id) WHERE payment_transaction_id IS NOT NULL;
CREATE INDEX idx_payment_refunds_customer ON payment_refunds (customer_id) WHERE customer_id IS NOT NULL;
CREATE INDEX idx_coin_transactions_user ON coin_transactions (user_id);
CREATE INDEX idx_withdrawal_requests_wallet_transaction ON withdrawal_requests (wallet_transaction_id) WHERE wallet_transaction_id IS NOT NULL;

-- Danh mục và sản phẩm
CREATE INDEX idx_product_images_product ON product_images (product_id);
CREATE INDEX idx_product_images_variant ON product_images (variant_id) WHERE variant_id IS NOT NULL;
CREATE INDEX idx_products_brand ON products (brand_id) WHERE brand_id IS NOT NULL;
CREATE INDEX idx_categories_parent ON categories (parent_id) WHERE parent_id IS NOT NULL;
CREATE INDEX idx_user_wishlists_product ON user_wishlists (product_id);
CREATE INDEX idx_product_view_stats_vendor_stat_date ON product_view_stats (vendor_id, stat_date);

-- Khuyến mãi
CREATE INDEX idx_voucher_usages_order ON voucher_usages (order_id) WHERE order_id IS NOT NULL;
CREATE INDEX idx_voucher_usages_user ON voucher_usages (user_id);
CREATE INDEX idx_user_vouchers_voucher ON user_vouchers (voucher_id);
CREATE INDEX idx_voucher_products_product ON voucher_products (product_id);
CREATE INDEX idx_voucher_categories_category ON voucher_categories (category_id);
CREATE INDEX idx_voucher_excluded_products_product ON voucher_excluded_products (product_id);
CREATE INDEX idx_voucher_excluded_categories_category ON voucher_excluded_categories (category_id);
CREATE INDEX idx_flash_sale_items_product ON flash_sale_items (product_id);
CREATE INDEX idx_flash_sale_purchases_campaign ON flash_sale_purchases (campaign_id);
CREATE INDEX idx_flash_sale_purchases_product_variant ON flash_sale_purchases (product_variant_id);
CREATE INDEX idx_flash_sale_purchases_user ON flash_sale_purchases (user_id);

-- Theo dõi, chat, đánh giá, trả hàng, nhân viên
CREATE INDEX idx_shop_follows_vendor ON shop_follows (vendor_id);
CREATE INDEX idx_messages_sender ON messages (sender_id);
CREATE INDEX idx_product_reviews_customer ON product_reviews (customer_id);
CREATE INDEX idx_review_reports_reporter ON review_reports (reporter_id);
CREATE INDEX idx_refund_request_items_order_item ON refund_request_items (order_item_id);
CREATE INDEX idx_refund_requests_requested_by_user ON refund_requests (requested_by_user_id);
CREATE INDEX idx_staff_permissions_staff_user ON staff_permissions (staff_user_id);
