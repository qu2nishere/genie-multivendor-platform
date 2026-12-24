// Cổng "dòng hàng đã mua" cho đánh giá — module order cài (plan 2026-11-28 C7 N1, D2, D8; README mục 3)
package com.genie.social.review.application;

import java.util.Optional;

/**
 * {@code social} không import {@code order} (vòng {@code order → social → order}): thông tin đơn cần cho đánh giá đi qua cổng
 * này, {@code order} cài ({@code ReviewEligibilityImpl}). Bản mặc định ở {@link ReviewPorts} coi như không có dòng hàng nào.
 */
public interface ReviewEligibility {

    /**
     * Một dòng hàng đã đặt.
     *
     * @param vendorUserId {@code users.id} của chủ shop bán dòng này
     * @param reviewable   đơn hoàn tất, hoặc khách đã bấm "Đã nhận hàng" và không có yêu cầu trả hàng đang mở
     */
    record PurchasedLine(long orderItemId, long orderId, long customerId, long productId, long vendorUserId,
                         boolean reviewable) {
    }

    /** Dòng hàng theo id — người gọi tự kiểm {@code customerId} (IDOR). */
    Optional<PurchasedLine> line(long orderItemId);

    /** Bật {@code orders.is_reviewed} khi mọi dòng của đơn đã có đánh giá (D8). Chạy trong transaction của người gọi. */
    void markReviewed(long orderId);
}
