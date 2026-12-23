// Đánh giá phía shop — GET /seller/reviews, PUT /seller/reviews/{id}/reply (UC-SOC-04; API_SPEC 10.8; plan 2026-11-28 C7 R04.01)
package com.genie.social.review.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.common.api.PageResponse;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import com.genie.social.review.application.ReviewViews.Reviewer;
import com.genie.social.review.application.ReviewViews.SellerReview;
import com.genie.social.review.application.ReviewViews.SellerSummary;
import com.genie.social.review.application.ReviewViews.Sentiment;
import com.genie.social.review.application.ReviewViews.ShopReply;
import com.genie.social.review.domain.ProductReview;
import com.genie.social.review.domain.ProductReviewRepository;
import com.genie.social.review.event.ReviewRepliedEvent;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Chỉ đánh giá có {@code vendor_id = me} (IDOR → 404). Danh sách gồm cả đánh giá đã bị ẩn ({@code is_visible}); điểm TB /
 * phân bố sao chỉ tính đánh giá đang hiện (như điểm shop công khai). Phản hồi một lần ({@link ProductReview#reply}).
 */
@Service
public class SellerReviewService {

    public static final int MAX_REPLY = 500;
    public static final int DEFAULT_SIZE = 20;

    /**
     * "Cần chú ý" (API 10.8, plan 2026-12-23 rà soát F06): từ 3 sao trở xuống <b>hoặc</b> AI báo tiêu cực với độ tin cậy từ
     * 0,85 — khách chấm 5 sao nhưng viết lời chê. Chưa phân tích thì chỉ xét theo sao. Tên enum giữ nguyên (NFR-12).
     */
    private static final String NEEDS_ATTENTION = "(r.rating <= 3 OR " + ReviewModerationService.AI_NEGATIVE + ")";

    public enum Filter {
        ALL("TRUE"), UNREPLIED("r.vendor_reply IS NULL"), LOW_RATING(NEEDS_ATTENTION);

        final String sql;

        Filter(String sql) {
            this.sql = sql;
        }
    }

    public record Page(List<SellerReview> items, PageResponse.Pagination pagination, SellerSummary summary) {
    }

    private final JdbcTemplate jdbc;
    private final ProductReviewRepository reviews;
    private final ReviewMedia media;
    private final ObjectMapper json;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public SellerReviewService(JdbcTemplate jdbc, ProductReviewRepository reviews, ReviewMedia media, ObjectMapper json,
                               ApplicationEventPublisher events, Clock clock) {
        this.jdbc = jdbc;
        this.reviews = reviews;
        this.media = media;
        this.json = json;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page list(long vendorUserId, String filter, Integer page, Integer size) {
        Filter f = parse(filter);
        int p = page == null || page < 1 ? 1 : page;
        int s = size == null ? DEFAULT_SIZE : Math.max(1, Math.min(ReviewQueryService.MAX_SIZE, size));
        long total = jdbc.queryForObject("SELECT count(*) FROM product_reviews r WHERE r.vendor_id = ? AND " + f.sql,
                Long.class, vendorUserId);
        List<SellerReview> items = jdbc.query("""
                SELECT r.id, r.rating, r.comment, r.image_urls_json::text AS images, r.video_url, r.vendor_reply,
                       r.vendor_replied_at, r.created_at, r.is_anonymous, r.is_visible, r.product_id,
                       r.aspect_sentiment_json::text AS sentiment, p.name AS product_name,
                       cp.full_name, cp.avatar_url, u.email,
                       %s AS variant_name,
                       EXISTS (SELECT 1 FROM review_reports rr WHERE rr.review_id = r.id AND rr.reporter_id = ?) AS reported
                FROM product_reviews r
                JOIN products p ON p.id = r.product_id
                JOIN users u ON u.id = r.customer_id
                LEFT JOIN customer_profiles cp ON cp.user_id = r.customer_id
                LEFT JOIN order_items oi ON oi.id = r.order_item_id
                LEFT JOIN product_variants v ON v.id = oi.product_variant_id
                WHERE r.vendor_id = ? AND %s
                ORDER BY r.created_at DESC, r.id DESC
                LIMIT ? OFFSET ?""".formatted(ReviewQueryService.VARIANT_NAME, f.sql),
                (rs, n) -> toView(rs), vendorUserId, vendorUserId, s, (long) (p - 1) * s);
        return new Page(items, PageResponse.Pagination.of(p, s, total), summary(vendorUserId));
    }

    private SellerReview toView(ResultSet rs) throws SQLException {
        boolean anonymous = rs.getBoolean("is_anonymous");
        String reply = rs.getString("vendor_reply");
        return new SellerReview(rs.getLong("id"),
                new Reviewer(ReviewNames.display(rs.getString("full_name"), rs.getString("email"), anonymous),
                        anonymous ? null : rs.getString("avatar_url")),
                rs.getInt("rating"), rs.getLong("product_id"), rs.getString("product_name"), rs.getString("variant_name"),
                rs.getString("comment"), media.views(rs.getString("images"), rs.getString("video_url")),
                rs.getObject("created_at", OffsetDateTime.class),
                reply == null ? null : new ShopReply(reply, rs.getObject("vendor_replied_at", OffsetDateTime.class)),
                rs.getBoolean("reported"), rs.getBoolean("is_visible"), sentiment(rs.getString("sentiment")));
    }

    /** {@code aspect_sentiment_json} → {@code {label, score}} (null khi chưa phân tích). */
    Sentiment sentiment(String raw) {
        return parseSentiment(json, raw);
    }

    static Sentiment parseSentiment(ObjectMapper json, String raw) {
        if (raw == null) {
            return null;
        }
        try {
            JsonNode n = json.readTree(raw);
            if (!n.hasNonNull("overall")) {
                return null;
            }
            return new Sentiment(n.get("overall").asText(), n.path("score").asDouble());
        } catch (Exception e) {
            return null;
        }
    }

    private SellerSummary summary(long vendorUserId) {
        Map<String, Object> r = jdbc.queryForMap("""
                SELECT count(*) FILTER (WHERE r.is_visible) AS visible,
                       COALESCE(ROUND((AVG(r.rating) FILTER (WHERE r.is_visible))::numeric, 1), 0) AS avg,
                       count(*) FILTER (WHERE r.is_visible AND r.rating = 5) AS s5,
                       count(*) FILTER (WHERE r.is_visible AND r.rating = 4) AS s4,
                       count(*) FILTER (WHERE r.is_visible AND r.rating = 3) AS s3,
                       count(*) FILTER (WHERE r.is_visible AND r.rating = 2) AS s2,
                       count(*) FILTER (WHERE r.is_visible AND r.rating = 1) AS s1,
                       count(*) AS all_count,
                       count(*) FILTER (WHERE r.vendor_reply IS NULL) AS unreplied,
                       count(*) FILTER (WHERE %s) AS low
                FROM product_reviews r WHERE r.vendor_id = ?""".formatted(NEEDS_ATTENTION), vendorUserId);
        Map<String, Long> dist = new LinkedHashMap<>();
        for (int star = 5; star >= 1; star--) {
            dist.put(String.valueOf(star), ReviewQueryService.num(r.get("s" + star)));
        }
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("ALL", ReviewQueryService.num(r.get("all_count")));
        counts.put("UNREPLIED", ReviewQueryService.num(r.get("unreplied")));
        counts.put("LOW_RATING", ReviewQueryService.num(r.get("low")));
        return new SellerSummary(((Number) r.get("avg")).doubleValue(), ReviewQueryService.num(r.get("visible")), dist,
                counts);
    }

    /** {@code 200 { content, replied_at }}. */
    @Transactional
    public ShopReply reply(long vendorUserId, long reviewId, String content) {
        String text = ReviewText.plain(content);
        if (text == null) {
            throw InvalidRequestException.of("content", "REQUIRED", content, "Nhập nội dung phản hồi.");
        }
        if (ReviewText.length(text) > MAX_REPLY) {
            throw InvalidRequestException.of("content", "TOO_LONG", ReviewText.length(text),
                    "Phản hồi tối đa " + MAX_REPLY + " ký tự.");
        }
        if (PhoneNumberGuard.containsPhone(text)) {
            throw new BusinessException(ErrorCode.REVIEW_REPLY_HAS_PHONE);
        }
        ProductReview review = reviews.findByIdForUpdate(reviewId)
                .filter(r -> r.getVendorId() == vendorUserId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (review.getVendorReply() != null) {
            throw new BusinessException(ErrorCode.REVIEW_ALREADY_REPLIED);
        }
        review.reply(text, OffsetDateTime.now(clock));
        events.publishEvent(new ReviewRepliedEvent(review.getId(), review.getCustomerId(), vendorUserId,
                review.getProductId()));
        return new ShopReply(review.getVendorReply(), review.getVendorRepliedAt());
    }

    private static Filter parse(String filter) {
        if (filter == null || filter.isBlank()) {
            return Filter.ALL;
        }
        try {
            return Filter.valueOf(filter.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw InvalidRequestException.of("filter", "INVALID_VALUE", filter, "filter ∈ ALL, UNREPLIED, LOW_RATING.");
        }
    }
}
