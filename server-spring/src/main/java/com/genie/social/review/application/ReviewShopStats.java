// Cổng tính lại điểm shop khi đánh giá đổi — module vendor cài (plan 2026-11-28 C7 N1, N3, D6)
package com.genie.social.review.application;

/**
 * {@code VendorProfile.applyRating(avg, count)} theo mọi đánh giá ĐANG HIỆN của shop; gọi trong cùng transaction, SAU
 * {@link ReviewProductStats#recompute} (thứ tự khóa products → vendor_profiles cố định để tránh deadlock).
 *
 * <p>{@code vendorUserId} = {@code users.id} của chủ shop ({@code product_reviews.vendor_id}).
 */
public interface ReviewShopStats {

    void recompute(long vendorUserId);
}
