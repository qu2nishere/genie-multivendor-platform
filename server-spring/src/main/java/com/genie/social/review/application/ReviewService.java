// Đánh giá sản phẩm đã mua — POST /me/reviews (UC-SOC-03; API_SPEC 7.9; plan 2026-11-28 C7 R03.01 — D1, D2, D4, D6, D7, D8)
package com.genie.social.review.application;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import com.genie.common.storage.UploadPurpose;
import com.genie.common.storage.UploadService;
import com.genie.social.review.domain.ProductReview;
import com.genie.social.review.domain.ProductReviewRepository;
import com.genie.social.review.event.ReviewCreatedEvent;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Một transaction (plan mục 3): kiểm dòng hàng (cổng {@link ReviewEligibility}) → lưu {@link ProductReview} → chuyển tệp
 * {@code tmp/} sang {@code review/{id}/} → tính lại điểm sản phẩm rồi shop → +50 Điểm khi có ảnh / video → bật
 * {@code orders.is_reviewed} → phát {@link ReviewCreatedEvent} (PhoBERT nghe sau commit).
 */
@Service
public class ReviewService {

    public static final int MAX_CONTENT = 1000;
    public static final int MAX_IMAGES = 5;
    public static final int MEDIA_BONUS = 50;

    /** Lệnh tạo đánh giá (đã qua kiểm định dạng ở controller). */
    public record CreateCommand(long orderItemId, int rating, String content, List<String> imageKeys, String videoKey,
                                boolean anonymous) {
    }

    /** {@code 201 { id, coins_awarded }} — API 7.9. */
    public record Created(long id, int coinsAwarded) {
    }

    private final ProductReviewRepository reviews;
    private final ReviewEligibility eligibility;
    private final ReviewProductStats productStats;
    private final ReviewShopStats shopStats;
    private final ReviewCoinBonus coinBonus;
    private final UploadService uploads;
    private final ReviewMedia media;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ReviewService(ProductReviewRepository reviews, ReviewEligibility eligibility, ReviewProductStats productStats,
                         ReviewShopStats shopStats, ReviewCoinBonus coinBonus, UploadService uploads, ReviewMedia media,
                         ApplicationEventPublisher events, Clock clock) {
        this.reviews = reviews;
        this.eligibility = eligibility;
        this.productStats = productStats;
        this.shopStats = shopStats;
        this.coinBonus = coinBonus;
        this.uploads = uploads;
        this.media = media;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public Created create(long userId, CreateCommand cmd) {
        if (cmd.rating() < 1 || cmd.rating() > 5) {
            throw InvalidRequestException.of("rating", "OUT_OF_RANGE", cmd.rating(), "Số sao từ 1 đến 5.");
        }
        String content = ReviewText.plain(cmd.content());
        if (ReviewText.length(content) > MAX_CONTENT) {
            throw InvalidRequestException.of("content", "TOO_LONG", ReviewText.length(content),
                    "Nhận xét tối đa " + MAX_CONTENT + " ký tự.");
        }
        List<String> imageKeys = new ArrayList<>(new LinkedHashSet<>(
                cmd.imageKeys() == null ? List.of() : cmd.imageKeys().stream().filter(k -> k != null && !k.isBlank()).toList()));
        if (imageKeys.size() > MAX_IMAGES) {
            throw InvalidRequestException.of("image_object_keys", "TOO_MANY", imageKeys.size(),
                    "Tối đa " + MAX_IMAGES + " ảnh.");
        }
        String videoKey = cmd.videoKey() == null || cmd.videoKey().isBlank() ? null : cmd.videoKey();

        // D2 — dòng hàng phải của chính người gọi (IDOR → 404), đơn đánh giá được (ReviewEligibility), chưa đánh giá
        ReviewEligibility.PurchasedLine line = eligibility.line(cmd.orderItemId())
                .filter(l -> l.customerId() == userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
        if (!line.reviewable()) {
            throw new BusinessException(ErrorCode.REVIEW_ORDER_NOT_COMPLETED);
        }
        if (reviews.existsByOrderItemId(line.orderItemId())) {
            throw new BusinessException(ErrorCode.REVIEW_ALREADY_EXISTS);
        }

        OffsetDateTime now = OffsetDateTime.now(clock);
        ProductReview review = ProductReview.builder()
                .orderItemId(line.orderItemId())
                .productId(line.productId())
                .customerId(userId)
                .vendorId(line.vendorUserId())
                .rating(cmd.rating())
                .comment(content)
                .isAnonymous(cmd.anonymous())
                .createdAt(now)
                .build();
        try {
            review = reviews.saveAndFlush(review);
        } catch (DataIntegrityViolationException e) {
            // hai request cùng dòng hàng đua nhau — UNIQUE order_item_id chặn bản thứ hai
            throw new BusinessException(ErrorCode.REVIEW_ALREADY_EXISTS);
        }

        // D4 — tệp tmp/ của chính người gọi → review/{id}/… (sai chủ / loại / dung lượng → 422, rollback)
        String prefix = "review/" + review.getId() + "/";
        List<String> stored = new ArrayList<>();
        for (String key : imageKeys) {
            stored.add(uploads.promoteTo(userId, UploadPurpose.REVIEW_IMAGE, key, prefix).objectKey());
        }
        review.setImageUrlsJson(media.toJson(stored));
        if (videoKey != null) {
            review.setVideoUrl(uploads.promoteTo(userId, UploadPurpose.REVIEW_VIDEO, videoKey, prefix).objectKey());
        }

        // D6 — thứ tự khóa products → vendor_profiles cố định
        productStats.recompute(line.productId());
        shopStats.recompute(line.vendorUserId());
        // D7 — +50 Điểm khi có ảnh hoặc video
        int coins = !stored.isEmpty() || review.getVideoUrl() != null
                ? coinBonus.grant(userId, review.getId(), MEDIA_BONUS) : 0;
        // D8
        eligibility.markReviewed(line.orderId());

        events.publishEvent(new ReviewCreatedEvent(review.getId(), line.productId(), line.vendorUserId(), content != null));
        return new Created(review.getId(), coins);
    }
}
