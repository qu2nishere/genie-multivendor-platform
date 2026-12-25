package com.genie.vendor.shop.application;

import java.util.Map;

/**
 * Số đếm trên khung Seller Center ({@code GET /seller/me → badges} — API_SPEC 10.1; plan Mở shop & KYC K03.07):
 * {@code orders_to_confirm} do {@code OrderBadgeContributor}, {@code unread_chats} do {@link ChatBadgeContributor}.
 */
public interface SellerBadgeContributor {

    /** Khóa snake_case → số đếm cho shop của chủ {@code vendorUserId}. */
    Map<String, Long> badgesOf(long vendorUserId);
}
