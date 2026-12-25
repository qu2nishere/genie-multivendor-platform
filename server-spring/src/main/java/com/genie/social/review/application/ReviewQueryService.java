// Danh sách đánh giá công khai — GET /public/products/{id}/reviews (UC-SOC-03 b11; API_SPEC 5.8; plan 2026-11-28 C7 R03.02, D12)
package com.genie.social.review.application;

import com.genie.common.api.PageResponse;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import com.genie.social.review.application.ReviewViews.PublicReview;
import com.genie.social.review.application.ReviewViews.PublicSummary;
import com.genie.social.review.application.ReviewViews.Reviewer;
import com.genie.social.review.application.ReviewViews.ShopReply;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * SQL read-model (tiền lệ tìm kiếm / trang shop — plan 2026-11-17 D6): JOIN thẳng {@code customer_profiles},
 * {@code order_items}, {@code product_variants} để lấy tên người đánh giá và phân loại đã mua — không import module khác.
 * Chỉ đánh giá {@code is_visible = TRUE}; không trả nhãn cảm xúc (UC-AI-07: không hiện cho khách).
 */
@Service
public class ReviewQueryService {

    public static final int DEFAULT_SIZE = 10;
    public static final int MAX_SIZE = 50;

    /** Phân loại đã mua: tên chụp lúc đặt, thiếu thì lấy tên biến thể rồi tới ghép giá trị thuộc tính. */
    static final String VARIANT_NAME = """
            COALESCE(oi.variant_name_snapshot, NULLIF(v.variant_name, ''),
                     (SELECT string_agg(e.value, ' / ') FROM jsonb_each_text(v.attributes_json) e))""";
    static final String HAS_MEDIA = """
            ((r.image_urls_json IS NOT NULL AND jsonb_typeof(r.image_urls_json) = 'array'
              AND jsonb_array_length(r.image_urls_json) > 0) OR r.video_url IS NOT NULL)""";

    public enum Sort { HELPFUL, NEWEST }

    public record Page(List<PublicReview> items, PageResponse.Pagination pagination, PublicSummary summary) {
    }

    private final JdbcTemplate jdbc;
    private final ReviewMedia media;

    public ReviewQueryService(JdbcTemplate jdbc, ReviewMedia media) {
        this.jdbc = jdbc;
        this.media = media;
    }

    @Transactional(readOnly = true)
    public Page publicList(long productId, Long viewerId, Integer rating, Boolean hasMedia, String sort, Integer page,
                           Integer size) {
        Boolean exists = jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM products WHERE id = ?)", Boolean.class, productId);
        if (!Boolean.TRUE.equals(exists)) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        if (rating != null && (rating < 1 || rating > 5)) {
            throw InvalidRequestException.of("rating", "OUT_OF_RANGE", rating, "Số sao từ 1 đến 5.");
        }
        Sort order = parseSort(sort);
        int p = page == null || page < 1 ? 1 : page;
        int s = size == null ? DEFAULT_SIZE : Math.max(1, Math.min(MAX_SIZE, size));

        StringBuilder where = new StringBuilder("r.product_id = ? AND r.is_visible = TRUE");
        List<Object> args = new ArrayList<>();
        args.add(productId);
        if (rating != null) {
            where.append(" AND r.rating = ?");
            args.add(rating);
        }
        if (Boolean.TRUE.equals(hasMedia)) {
            where.append(" AND ").append(HAS_MEDIA);
        }
        long total = jdbc.queryForObject("SELECT count(*) FROM product_reviews r WHERE " + where, Long.class, args.toArray());

        String orderBy = order == Sort.NEWEST ? "r.created_at DESC, r.id DESC"
                : "r.helpful_count DESC, r.created_at DESC, r.id DESC";
        List<Object> rowArgs = new ArrayList<>();
        rowArgs.add(viewerId == null ? -1L : viewerId);
        rowArgs.addAll(args);
        rowArgs.add(s);
        rowArgs.add((long) (p - 1) * s);
        List<PublicReview> items = jdbc.query("""
                SELECT r.id, r.rating, r.comment, r.image_urls_json::text AS images, r.video_url, r.vendor_reply,
                       r.vendor_replied_at, r.created_at, r.helpful_count, r.is_anonymous,
                       cp.full_name, cp.avatar_url, u.email,
                       %s AS variant_name,
                       EXISTS (SELECT 1 FROM review_helpful_votes hv WHERE hv.review_id = r.id AND hv.user_id = ?) AS mine
                FROM product_reviews r
                JOIN users u ON u.id = r.customer_id
                LEFT JOIN customer_profiles cp ON cp.user_id = r.customer_id
                LEFT JOIN order_items oi ON oi.id = r.order_item_id
                LEFT JOIN product_variants v ON v.id = oi.product_variant_id
                WHERE %s
                ORDER BY %s
                LIMIT ? OFFSET ?""".formatted(VARIANT_NAME, where, orderBy),
                (rs, n) -> toPublic(rs, viewerId != null), rowArgs.toArray());
        return new Page(items, PageResponse.Pagination.of(p, s, total), summary(productId));
    }

    private PublicReview toPublic(ResultSet rs, boolean withViewer) throws SQLException {
        boolean anonymous = rs.getBoolean("is_anonymous");
        Reviewer reviewer = new Reviewer(ReviewNames.display(rs.getString("full_name"), rs.getString("email"), anonymous),
                anonymous ? null : rs.getString("avatar_url"));
        String reply = rs.getString("vendor_reply");
        return new PublicReview(rs.getLong("id"), reviewer, anonymous, rs.getInt("rating"), rs.getString("variant_name"),
                rs.getString("comment"), media.views(rs.getString("images"), rs.getString("video_url")),
                rs.getObject("created_at", OffsetDateTime.class), rs.getInt("helpful_count"),
                withViewer ? rs.getBoolean("mine") : null,
                reply == null ? null : new ShopReply(reply, rs.getObject("vendor_replied_at", OffsetDateTime.class)));
    }

    /** Tổng hợp trên MỌI đánh giá đang hiện của sản phẩm (không theo bộ lọc). */
    PublicSummary summary(long productId) {
        Map<String, Object> r = jdbc.queryForMap("""
                SELECT count(*) AS total, COALESCE(ROUND(AVG(r.rating)::numeric, 1), 0) AS avg,
                       count(*) FILTER (WHERE r.rating = 5) AS s5, count(*) FILTER (WHERE r.rating = 4) AS s4,
                       count(*) FILTER (WHERE r.rating = 3) AS s3, count(*) FILTER (WHERE r.rating = 2) AS s2,
                       count(*) FILTER (WHERE r.rating = 1) AS s1, count(*) FILTER (WHERE %s) AS media
                FROM product_reviews r WHERE r.product_id = ? AND r.is_visible = TRUE""".formatted(HAS_MEDIA), productId);
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("ALL", num(r.get("total")));
        for (int star = 5; star >= 1; star--) {
            counts.put(String.valueOf(star), num(r.get("s" + star)));
        }
        counts.put("WITH_MEDIA", num(r.get("media")));
        return new PublicSummary(((Number) r.get("avg")).doubleValue(), num(r.get("total")), counts);
    }

    static long num(Object o) {
        return o == null ? 0 : ((Number) o).longValue();
    }

    private static Sort parseSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return Sort.HELPFUL;
        }
        try {
            return Sort.valueOf(sort.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw InvalidRequestException.of("sort", "INVALID_VALUE", sort, "sort ∈ HELPFUL, NEWEST.");
        }
    }
}
