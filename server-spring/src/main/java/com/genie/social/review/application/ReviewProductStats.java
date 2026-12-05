// Cổng tính lại điểm sản phẩm khi đánh giá đổi — module catalog cài (plan 2026-11-28 C7 N1, N3, D6)
package com.genie.social.review.application;

/**
 * {@code products.rating} = trung bình sao các đánh giá ĐANG HIỆN; gọi trong cùng transaction với thay đổi (tạo / ẩn / hiện),
 * khóa dòng {@code products} trước khi tính. Cài đặt xóa cache chi tiết sản phẩm sau commit.
 */
public interface ReviewProductStats {

    void recompute(long productId);
}
