// Sự kiện công khai: shop vừa phản hồi đánh giá (UC-SOC-04 b6; plan 2026-11-28 C7 D11) — chỉ ID + giá trị
package com.genie.social.review.event;

/** Phát trong transaction phản hồi; listener {@code AFTER_COMMIT} gửi thông báo {@code REVIEW_REPLIED} cho khách. */
public record ReviewRepliedEvent(long reviewId, long customerId, long vendorUserId, long productId) {
}
