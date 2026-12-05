// Thống kê cảm xúc đánh giá của shop — GET /seller/analytics/sentiment (UC-AI-07 b5, UC-VND-08 b8; API_SPEC 10.9; plan C7 R06.04, D17)
package com.genie.social.sentiment.application;

import com.genie.common.cache.JsonCache;
import com.genie.common.error.InvalidRequestException;
import com.fasterxml.jackson.databind.JavaType;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Chỉ đánh giá ĐANG HIỆN, có chữ, {@code score ≥ 0,6} (LLD 9.8). Kỳ tính theo ngày giờ Việt Nam; {@code previous_positive}
 * = kỳ liền trước cùng độ dài. Cache {@code sentiment:vendor:{id}:{range}[:{from}:{to}]} 10 phút, xóa theo tiền tố khi có
 * kết quả PhoBERT mới của shop ({@link SentimentResultService}).
 */
@Service
public class SellerSentimentStats {

    public static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    static final int TOP = 5;

    public record ProductCount(long productId, String name, long negative) {
    }

    public record Week(String weekStart, long positive, long neutral, long negative) {
    }

    /** API 10.9 {@code sentiment} + {@code weekly}, {@code top_negative_products}. */
    public record Stats(long analyzedCount, long positive, long neutral, long negative, long previousPositive,
                        ProductCount mostNegativeProduct, List<Week> weekly, List<ProductCount> topNegativeProducts) {
    }

    private record Window(OffsetDateTime from, OffsetDateTime to) {
        Window previous() {
            long seconds = ChronoUnit.SECONDS.between(from, to);
            return new Window(from.minusSeconds(seconds), from);
        }
    }

    private final JdbcTemplate jdbc;
    private final JsonCache cache;
    private final SentimentProperties props;
    private final Clock clock;
    private final JavaType statsType;

    public SellerSentimentStats(JdbcTemplate jdbc, JsonCache cache, SentimentProperties props, Clock clock) {
        this.jdbc = jdbc;
        this.cache = cache;
        this.props = props;
        this.clock = clock;
        this.statsType = cache.type(Stats.class);
    }

    @Transactional(readOnly = true)
    public Stats stats(long vendorUserId, String range, String from, String to) {
        String r = range == null || range.isBlank() ? "7d" : range.trim().toLowerCase();
        Window w = window(r, from, to);
        String key = SentimentResultService.cachePrefix(vendorUserId) + r
                + ("custom".equals(r) ? ":" + from + ":" + to : "");
        return cache.getOrLoad(key, statsType, props.statsTtl(), () -> load(vendorUserId, w));
    }

    private Window window(String range, String from, String to) {
        LocalDate today = LocalDate.now(clock.withZone(VN));
        OffsetDateTime end = today.plusDays(1).atStartOfDay(VN).toOffsetDateTime();
        return switch (range) {
            case "today" -> new Window(today.atStartOfDay(VN).toOffsetDateTime(), end);
            case "7d" -> new Window(today.minusDays(6).atStartOfDay(VN).toOffsetDateTime(), end);
            case "30d" -> new Window(today.minusDays(29).atStartOfDay(VN).toOffsetDateTime(), end);
            case "90d" -> new Window(today.minusDays(89).atStartOfDay(VN).toOffsetDateTime(), end);
            case "custom" -> custom(from, to);
            default -> throw InvalidRequestException.of("range", "INVALID_VALUE", range,
                    "range ∈ today, 7d, 30d, 90d, custom.");
        };
    }

    private static Window custom(String from, String to) {
        try {
            LocalDate f = LocalDate.parse(from);
            LocalDate t = LocalDate.parse(to);
            if (t.isBefore(f) || ChronoUnit.DAYS.between(f, t) > 366) {
                throw InvalidRequestException.of("to", "INVALID_RANGE", to, "Khoảng ngày không hợp lệ (tối đa 366 ngày).");
            }
            return new Window(f.atStartOfDay(VN).toOffsetDateTime(), t.plusDays(1).atStartOfDay(VN).toOffsetDateTime());
        } catch (DateTimeParseException | NullPointerException e) {
            throw InvalidRequestException.of("from", "INVALID_FORMAT", from, "from / to dạng YYYY-MM-DD.");
        }
    }

    private static final String BASE = """
            FROM product_reviews r
            WHERE r.vendor_id = ? AND r.is_visible = TRUE AND r.comment IS NOT NULL
              AND r.aspect_sentiment_json ->> 'overall' IS NOT NULL
              AND (r.aspect_sentiment_json ->> 'score')::numeric >= ?
              AND r.created_at >= ? AND r.created_at < ?""";

    private Stats load(long vendor, Window w) {
        Object[] args = {vendor, props.minScore(), w.from(), w.to()};
        Map<String, Object> c = jdbc.queryForMap("""
                SELECT count(*) AS total,
                       count(*) FILTER (WHERE r.aspect_sentiment_json ->> 'overall' = 'POSITIVE') AS pos,
                       count(*) FILTER (WHERE r.aspect_sentiment_json ->> 'overall' = 'NEUTRAL') AS neu,
                       count(*) FILTER (WHERE r.aspect_sentiment_json ->> 'overall' = 'NEGATIVE') AS neg
                """ + BASE, args);
        Window p = w.previous();
        Long previousPositive = jdbc.queryForObject("SELECT count(*) " + BASE
                + " AND r.aspect_sentiment_json ->> 'overall' = 'POSITIVE'", Long.class,
                vendor, props.minScore(), p.from(), p.to());
        List<Week> weekly = jdbc.query("""
                SELECT to_char(date_trunc('week', r.created_at AT TIME ZONE 'Asia/Ho_Chi_Minh'), 'YYYY-MM-DD') AS week,
                       count(*) FILTER (WHERE r.aspect_sentiment_json ->> 'overall' = 'POSITIVE') AS pos,
                       count(*) FILTER (WHERE r.aspect_sentiment_json ->> 'overall' = 'NEUTRAL') AS neu,
                       count(*) FILTER (WHERE r.aspect_sentiment_json ->> 'overall' = 'NEGATIVE') AS neg
                """ + BASE + " GROUP BY 1 ORDER BY 1",
                (rs, n) -> new Week(rs.getString("week"), rs.getLong("pos"), rs.getLong("neu"), rs.getLong("neg")), args);
        List<ProductCount> top = jdbc.query("""
                SELECT r.product_id, p.name, count(*) AS neg
                FROM product_reviews r JOIN products p ON p.id = r.product_id
                WHERE r.vendor_id = ? AND r.is_visible = TRUE AND r.comment IS NOT NULL
                  AND r.aspect_sentiment_json ->> 'overall' = 'NEGATIVE'
                  AND (r.aspect_sentiment_json ->> 'score')::numeric >= ?
                  AND r.created_at >= ? AND r.created_at < ?
                GROUP BY r.product_id, p.name ORDER BY neg DESC, r.product_id LIMIT ?""",
                (rs, n) -> new ProductCount(rs.getLong("product_id"), rs.getString("name"), rs.getLong("neg")),
                vendor, props.minScore(), w.from(), w.to(), TOP);
        return new Stats(num(c.get("total")), num(c.get("pos")), num(c.get("neu")), num(c.get("neg")),
                previousPositive == null ? 0 : previousPositive, top.isEmpty() ? null : top.get(0), weekly, top);
    }

    private static long num(Object o) {
        return o == null ? 0 : ((Number) o).longValue();
    }
}
