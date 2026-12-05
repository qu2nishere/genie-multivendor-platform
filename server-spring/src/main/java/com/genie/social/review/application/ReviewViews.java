// Dạng trả về của các API đánh giá (API_SPEC 5.8, 10.8, 11.5 — plan 2026-11-28 C7 D12, D14) — JSON snake_case
package com.genie.social.review.application;

import com.genie.social.review.application.ReviewMedia.MediaView;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

public final class ReviewViews {

    private ReviewViews() {
    }

    public record Reviewer(String displayName, String avatarUrl) {
    }

    public record ShopReply(String content, OffsetDateTime repliedAt) {
    }

    /** {@code sentiment} — chỉ shop / kiểm duyệt thấy (UC-AI-07). */
    public record Sentiment(String label, double score) {
    }

    /** Một đánh giá trên trang sản phẩm (API 5.8). {@code isHelpfulByMe = null} khi không gửi token. */
    public record PublicReview(long id, Reviewer reviewer, boolean isAnonymous, int rating, String variantName,
                               String content, List<MediaView> media, OffsetDateTime createdAt, int helpfulCount,
                               Boolean isHelpfulByMe, ShopReply shopReply) {
    }

    /** {@code summary} của 5.8: {@code counts} gồm {@code ALL, 5..1, WITH_MEDIA}. */
    public record PublicSummary(double ratingAvg, long ratingCount, Map<String, Long> counts) {
    }

    /** Một đánh giá ở Seller › Đánh giá (API 10.8). */
    public record SellerReview(long id, Reviewer reviewer, int rating, long productId, String productName,
                               String variantName, String content, List<MediaView> media, OffsetDateTime createdAt,
                               ShopReply reply, boolean isReportedByMe, boolean isVisible, Sentiment sentiment) {
    }

    /** {@code summary} của 10.8. */
    public record SellerSummary(double ratingAvg, long ratingCount, Map<String, Long> distribution,
                                Map<String, Long> counts) {
    }

    /** {@code PUT / DELETE /reviews/{id}/helpful-vote}. */
    public record HelpfulState(int helpfulCount, boolean isHelpfulByMe) {
    }
}
