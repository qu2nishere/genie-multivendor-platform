// Sự kiện công khai: vừa có đánh giá mới (UC-SOC-03 → UC-AI-07; plan 2026-11-28 C7 mục 3) — chỉ ID + giá trị
package com.genie.social.review.event;

/**
 * Phát trong transaction tạo đánh giá; {@code social.sentiment} nghe {@code AFTER_COMMIT} để gửi PhoBERT.
 *
 * @param hasText đánh giá có nội dung chữ (chỉ số sao → không phân tích cảm xúc)
 */
public record ReviewCreatedEvent(long reviewId, long productId, long vendorUserId, boolean hasText) {
}
