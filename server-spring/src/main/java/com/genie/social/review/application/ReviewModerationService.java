// Kiểm duyệt đánh giá — GET /admin/review-reports, PATCH /admin/reviews/{id} (UC-SOC-05 b2–5; API_SPEC 11.5; plan C7 R05.02, D14)
package com.genie.social.review.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.common.api.PageResponse;
import com.genie.common.audit.AuditAction;
import com.genie.common.audit.AuditLogger;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import com.genie.common.security.ClientInfo;
import com.genie.social.review.application.ReviewMedia.MediaView;
import com.genie.social.review.application.ReviewViews.Sentiment;
import com.genie.social.review.domain.ProductReview;
import com.genie.social.review.domain.ProductReviewRepository;
import com.genie.social.review.domain.ReviewReport;
import com.genie.social.review.domain.ReviewReportReason;
import com.genie.social.review.domain.ReviewReportRepository;
import com.genie.social.review.domain.ReviewReportStatus;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Hàng chờ gộp theo ĐÁNH GIÁ. {@code PENDING} sắp theo UC-SOC-05 b2 / UC-AI-07 b6: (1) ≥ 3 báo cáo chờ, (2) PhoBERT
 * {@code NEGATIVE} với {@code score ≥ 0,85}, (3) báo cáo mới nhất — AI chỉ ưu tiên, không tự ẩn (N4). Ẩn / hiện lại tính lại
 * điểm sản phẩm + shop trong cùng transaction (N3) và ghi {@code system_logs} (N6).
 */
@Service
public class ReviewModerationService {

    public static final int PRIORITY_REPORTS = 3;
    public static final double PRIORITY_NEGATIVE_SCORE = 0.85;
    static final int MAX_REPORTS_SHOWN = 20;

    public enum State {
        PENDING("g.pending > 0"),
        HIDDEN("g.pending = 0 AND r.is_visible = FALSE"),
        RESOLVED("g.pending = 0 AND r.is_visible = TRUE");

        final String sql;

        State(String sql) {
            this.sql = sql;
        }
    }

    public record ReportLine(String reason, String note, String reporterMasked, boolean isVendor, OffsetDateTime createdAt) {
    }

    /** Một dòng hàng chờ (API 11.5). */
    public record QueueItem(long reviewId, String code, long productId, String productName, String reviewerMasked, int rating,
                            String content, List<MediaView> media, OffsetDateTime createdAt, int reportCount,
                            String topReason, boolean reportedByVendor, String state, Sentiment sentiment,
                            OffsetDateTime latestReportedAt, List<ReportLine> reports) {
    }

    public record Page(List<QueueItem> items, PageResponse.Pagination pagination, Map<String, Object> summary) {
    }

    /** {@code 200} của PATCH. */
    public record Moderated(long reviewId, boolean isVisible, String state) {
    }

    private static final String GROUPS = """
            WITH g AS (
                SELECT rr.review_id,
                       count(*) FILTER (WHERE rr.status = 'PENDING') AS pending,
                       count(*) AS total,
                       max(rr.created_at) AS latest,
                       max(rr.resolved_at) AS resolved_at
                FROM review_reports rr GROUP BY rr.review_id)
            """;
    /** AI báo tiêu cực đủ tin cậy; bí danh bảng {@code r}. Dùng chung với tab "Cần chú ý" của shop. */
    static final String AI_NEGATIVE = """
            COALESCE(r.aspect_sentiment_json ->> 'overall' = 'NEGATIVE'
                     AND (r.aspect_sentiment_json ->> 'score')::numeric >= %s, FALSE)""".formatted(PRIORITY_NEGATIVE_SCORE);

    private final NamedParameterJdbcTemplate jdbc;
    private final ProductReviewRepository reviews;
    private final ReviewReportRepository reports;
    private final ReviewProductStats productStats;
    private final ReviewShopStats shopStats;
    private final ReviewMedia media;
    private final ObjectMapper json;
    private final AuditLogger audit;
    private final Clock clock;

    public ReviewModerationService(NamedParameterJdbcTemplate jdbc, ProductReviewRepository reviews,
                                   ReviewReportRepository reports, ReviewProductStats productStats,
                                   ReviewShopStats shopStats, ReviewMedia media, ObjectMapper json, AuditLogger audit,
                                   Clock clock) {
        this.jdbc = jdbc;
        this.reviews = reviews;
        this.reports = reports;
        this.productStats = productStats;
        this.shopStats = shopStats;
        this.media = media;
        this.json = json;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page queue(String state, Integer page, Integer size) {
        State st = parse(state);
        int p = page == null || page < 1 ? 1 : page;
        int s = size == null ? 20 : Math.max(1, Math.min(100, size));
        String order = st == State.PENDING
                ? "(g.pending >= " + PRIORITY_REPORTS + ") DESC, " + AI_NEGATIVE + " DESC, g.latest DESC, r.id DESC"
                : "g.resolved_at DESC NULLS LAST, r.id DESC";
        MapSqlParameterSource args = new MapSqlParameterSource().addValue("limit", s).addValue("offset", (long) (p - 1) * s);
        long total = jdbc.queryForObject(GROUPS + "SELECT count(*) FROM g JOIN product_reviews r ON r.id = g.review_id WHERE "
                + st.sql, args, Long.class);
        List<QueueItem> items = jdbc.query(GROUPS + """
                SELECT r.id, r.product_id, p.name AS product_name, r.rating, r.comment, r.image_urls_json::text AS images,
                       r.video_url, r.created_at, r.is_visible, r.aspect_sentiment_json::text AS sentiment,
                       cp.full_name, u.email, g.pending, g.total, g.latest,
                       (SELECT x.reason FROM review_reports x WHERE x.review_id = r.id
                        GROUP BY x.reason ORDER BY count(*) DESC, x.reason LIMIT 1) AS top_reason,
                       EXISTS (SELECT 1 FROM review_reports x WHERE x.review_id = r.id AND x.reporter_id = r.vendor_id)
                           AS by_vendor
                FROM g
                JOIN product_reviews r ON r.id = g.review_id
                JOIN products p ON p.id = r.product_id
                JOIN users u ON u.id = r.customer_id
                LEFT JOIN customer_profiles cp ON cp.user_id = r.customer_id
                WHERE %s
                ORDER BY %s
                LIMIT :limit OFFSET :offset""".formatted(st.sql, order), args, (rs, n) -> {
                    boolean visible = rs.getBoolean("is_visible");
                    int pending = rs.getInt("pending");
                    String itemState = pending > 0 ? "PENDING" : visible ? "RESOLVED" : "HIDDEN";
                    return new QueueItem(rs.getLong("id"), "RV-" + rs.getLong("id"), rs.getLong("product_id"),
                            rs.getString("product_name"),
                            ReviewNames.mask(ReviewNames.display(rs.getString("full_name"), rs.getString("email"), false)),
                            rs.getInt("rating"), rs.getString("comment"),
                            media.views(rs.getString("images"), rs.getString("video_url")),
                            rs.getObject("created_at", OffsetDateTime.class),
                            st == State.PENDING ? pending : rs.getInt("total"), rs.getString("top_reason"),
                            rs.getBoolean("by_vendor"), itemState,
                            SellerReviewService.parseSentiment(json, rs.getString("sentiment")),
                            rs.getObject("latest", OffsetDateTime.class), List.of());
                });
        items = withReports(items);
        return new Page(items, PageResponse.Pagination.of(p, s, total), Map.of("counts", counts()));
    }

    private List<QueueItem> withReports(List<QueueItem> items) {
        if (items.isEmpty()) {
            return items;
        }
        List<Long> ids = items.stream().map(QueueItem::reviewId).toList();
        Map<Long, List<ReportLine>> byReview = new HashMap<>();
        jdbc.query("""
                SELECT x.review_id, x.reason, x.note, x.created_at, cp.full_name, u.email,
                       (x.reporter_id = r.vendor_id) AS is_vendor
                FROM review_reports x
                JOIN product_reviews r ON r.id = x.review_id
                JOIN users u ON u.id = x.reporter_id
                LEFT JOIN customer_profiles cp ON cp.user_id = x.reporter_id
                WHERE x.review_id IN (:ids)
                ORDER BY x.created_at DESC, x.id DESC""", new MapSqlParameterSource("ids", ids), rs -> {
                    List<ReportLine> list = byReview.computeIfAbsent(rs.getLong("review_id"), k -> new ArrayList<>());
                    if (list.size() < MAX_REPORTS_SHOWN) {
                        list.add(new ReportLine(rs.getString("reason"), rs.getString("note"),
                                ReviewNames.mask(ReviewNames.display(rs.getString("full_name"), rs.getString("email"), false)),
                                rs.getBoolean("is_vendor"), rs.getObject("created_at", OffsetDateTime.class)));
                    }
                });
        return items.stream().map(i -> new QueueItem(i.reviewId(), i.code(), i.productId(), i.productName(),
                i.reviewerMasked(), i.rating(), i.content(), i.media(), i.createdAt(), i.reportCount(), i.topReason(),
                i.reportedByVendor(), i.state(), i.sentiment(), i.latestReportedAt(),
                byReview.getOrDefault(i.reviewId(), List.of()))).collect(Collectors.toList());
    }

    private Map<String, Long> counts() {
        Map<String, Object> r = jdbc.queryForMap(GROUPS + """
                SELECT count(*) FILTER (WHERE %s) AS pending, count(*) FILTER (WHERE %s) AS hidden,
                       count(*) FILTER (WHERE %s) AS resolved
                FROM g JOIN product_reviews r ON r.id = g.review_id""".formatted(State.PENDING.sql, State.HIDDEN.sql,
                State.RESOLVED.sql), new MapSqlParameterSource());
        Map<String, Long> out = new LinkedHashMap<>();
        out.put("PENDING", ReviewQueryService.num(r.get("pending")));
        out.put("HIDDEN", ReviewQueryService.num(r.get("hidden")));
        out.put("RESOLVED", ReviewQueryService.num(r.get("resolved")));
        return out;
    }

    /**
     * {@code is_visible = false} → ẩn; {@code true} với đánh giá đang ẩn → hiện lại; {@code true} với đánh giá đang hiện →
     * "Giữ hiển thị". Mọi báo cáo {@code PENDING} được đóng theo kết quả.
     */
    @Transactional
    public Moderated moderate(long staffId, long reviewId, boolean visible, String reason, String note, ClientInfo client) {
        String why = reason == null || reason.isBlank() ? null : parseReason(reason);
        String text = ReviewText.plain(note);
        if (ReviewText.length(text) > 500) {
            throw InvalidRequestException.of("note", "TOO_LONG", ReviewText.length(text), "Ghi chú tối đa 500 ký tự.");
        }
        ProductReview review = reviews.findByIdForUpdate(reviewId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<ReviewReport> pending = reports.findByReviewIdAndStatus(reviewId, ReviewReportStatus.PENDING);
        boolean wasVisible = Boolean.TRUE.equals(review.getIsVisible());
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("product_id", review.getProductId());
        details.put("rating", review.getRating());
        details.put("pending_reports", pending.size());
        if (why != null) {
            details.put("reason", why);
        }
        if (text != null) {
            details.put("note", text);
        }

        if (!visible) {
            pending.forEach(r -> r.resolve(ReviewReportStatus.RESOLVED_HIDDEN, staffId, now));
            if (wasVisible) {
                review.hide();
                reviews.flush();                 // tính lại điểm bằng SQL phải thấy is_visible mới
                recompute(review);
                audit.record(AuditAction.REVIEW_HIDDEN, staffId, String.valueOf(reviewId), details, client, true);
            }
        } else {
            pending.forEach(r -> r.resolve(ReviewReportStatus.RESOLVED_KEPT, staffId, now));
            if (!wasVisible) {
                review.restore();
                reviews.flush();
                recompute(review);
                audit.record(AuditAction.REVIEW_RESTORED, staffId, String.valueOf(reviewId), details, client, true);
            }
        }
        boolean nowVisible = Boolean.TRUE.equals(review.getIsVisible());
        return new Moderated(reviewId, nowVisible, nowVisible ? "RESOLVED" : "HIDDEN");
    }

    private void recompute(ProductReview review) {
        productStats.recompute(review.getProductId());
        shopStats.recompute(review.getVendorId());
    }

    private static String parseReason(String reason) {
        try {
            return ReviewReportReason.valueOf(reason.trim().toUpperCase()).name();
        } catch (IllegalArgumentException e) {
            throw InvalidRequestException.of("reason", "INVALID_VALUE", reason, "Lý do ∈ SPAM, OFFENSIVE, FAKE_PURCHASE.");
        }
    }

    private static State parse(String state) {
        if (state == null || state.isBlank()) {
            return State.PENDING;
        }
        try {
            return State.valueOf(state.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw InvalidRequestException.of("state", "INVALID_VALUE", state, "state ∈ PENDING, HIDDEN, RESOLVED.");
        }
    }
}
