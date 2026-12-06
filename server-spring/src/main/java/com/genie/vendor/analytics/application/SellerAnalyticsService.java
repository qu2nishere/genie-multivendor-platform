// Phân tích bán hàng của shop — UC-VND-08 b1–7 (API_SPEC 10.9, 10.2 revenue; plan C10 D5, D6, D11, D13, Q03.03)
package com.genie.vendor.analytics.application;

import com.genie.common.cache.JsonCache;
import com.genie.vendor.shop.application.SellerContext;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Số liệu đọc bằng {@link SellerReportQueries}, cache Redis {@value #TTL_MINUTES} phút theo khóa
 * {@code analytics:vendor:{vendorUserId}:{endpoint}:{tham số}} (Redis lỗi → đọc CSDL). Không dữ liệu → số 0, chuỗi đủ điểm.
 */
@Service
@Transactional(readOnly = true)
public class SellerAnalyticsService {

    static final int TTL_MINUTES = 5;
    static final Duration TTL = Duration.ofMinutes(TTL_MINUTES);

    private final SellerReportQueries q;
    private final SellerContext sellers;
    private final JsonCache cache;
    private final com.genie.catalog.product.application.MediaUrls media;
    private final Clock clock;

    public SellerAnalyticsService(SellerReportQueries q, SellerContext sellers, JsonCache cache,
                                  com.genie.catalog.product.application.MediaUrls media, Clock clock) {
        this.q = q;
        this.sellers = sellers;
        this.cache = cache;
        this.media = media;
        this.clock = clock;
    }

    // ---------- Hình dạng phản hồi (API 10.9) ----------

    public record Period(String from, String to, String comparisonLabel) {
    }

    public record Gross(long gross, long previous) {
    }

    public record Count(long count, long previous) {
    }

    public record Point(String label, long value) {
    }

    public record Chart(String granularity, List<Point> points) {
    }

    public record NetRevenue(long net, long commission, double commissionRate, long shopVoucherCost) {
    }

    public record Health(long lostDisputes, long autoConfirmedOrders) {
    }

    public record Overview(Period period, Gross revenue, Count orders, Count visits, Chart chart, NetRevenue netRevenue,
                           Map<String, Long> outcomes,
                           @com.fasterxml.jackson.annotation.JsonProperty("health_30d") Health health30d) {
    }

    public record TrafficSource(String source, long visits, double sharePercent, Double conversionRate) {
    }

    public record TopProduct(long productId, String name, String imageUrl, long sold, long revenue,
                             double revenueSharePercent, Double conversionRate) {
    }

    public record TopProducts(List<TopProduct> items, long totalRevenue) {
    }

    /** {@code GET /seller/analytics/revenue} — {@code previousTotal = null} với {@code 12m}. */
    public record Revenue(long total, Long previousTotal, List<Point> points) {
    }

    // ---------- 10.9 ----------

    public Overview overview(long userId, String range, String from, String to) {
        long v = vendor(userId);
        LocalDate today = ReportRange.today(clock);
        ReportRange r = ReportRange.parse(range, from, to, today);
        return cache.getOrLoad(key(v, "overview", r, today), cache.type(Overview.class), TTL, () -> loadOverview(v, r, today));
    }

    private Overview loadOverview(long v, ReportRange r, LocalDate today) {
        ReportRange prev = r.previous();
        SellerReportQueries.Totals cur = q.totals(v, r.start(), r.end());
        SellerReportQueries.Totals before = q.totals(v, prev.start(), prev.end());
        boolean hourly = "today".equals(r.key());
        Map<String, Long> series = q.grossSeries(v, r.start(), r.end(), hourly ? "hour" : "day");
        List<Point> points = hourly ? hours(series) : days(series, r.from(), r.to());
        ReportRange last30 = ReportRange.lastDays("30d", 30, today, "PREVIOUS_30_DAYS");
        return new Overview(
                new Period(r.from().toString(), r.to().toString(), r.comparisonLabel()),
                new Gross(cur.gross(), before.gross()),
                new Count(cur.orders(), before.orders()),
                new Count(q.visits(v, r.from(), r.to()).views(), q.visits(v, prev.from(), prev.to()).views()),
                new Chart(hourly ? "HOUR" : "DAY", points),
                new NetRevenue(cur.gross() - cur.commission() - cur.shopVoucher(), cur.commission(),
                        percent(cur.commission(), cur.gross()), cur.shopVoucher()),
                q.outcomes(v, r.start(), r.end()),
                new Health(q.lostDisputes(v, last30.start(), last30.end()), q.autoConfirmed(v, last30.start(), last30.end())));
    }

    public List<TrafficSource> trafficSources(long userId, String range, String from, String to) {
        long v = vendor(userId);
        LocalDate today = ReportRange.today(clock);
        ReportRange r = ReportRange.parse(range == null ? "30d" : range, from, to, today);
        TrafficSource[] arr = cache.getOrLoad(key(v, "traffic", r, today), cache.type(TrafficSource[].class), TTL, () -> {
            Map<String, Long> by = new LinkedHashMap<>();
            SellerReportQueries.SOURCES.forEach(s -> by.put(s, 0L));
            q.visitsBySource(v, r.from(), r.to()).forEach(row -> by.merge(row.source(), row.views(), Long::sum));
            long total = by.values().stream().mapToLong(Long::longValue).sum();
            return by.entrySet().stream()
                    .map(e -> new TrafficSource(e.getKey(), e.getValue(), percent(e.getValue(), total), null))
                    .sorted(Comparator.comparingLong(TrafficSource::visits).reversed())
                    .toArray(TrafficSource[]::new);
        });
        return List.of(arr);
    }

    public TopProducts topProducts(long userId, String range, String from, String to, Integer limit) {
        long v = vendor(userId);
        int n = limit == null ? 5 : limit;
        if (n < 1 || n > 20) {
            throw com.genie.common.error.InvalidRequestException.of("limit", "OUT_OF_RANGE", limit, "limit từ 1 đến 20.");
        }
        LocalDate today = ReportRange.today(clock);
        ReportRange r = ReportRange.parse(range == null ? "30d" : range, from, to, today);
        return cache.getOrLoad(key(v, "top:" + n, r, today), cache.type(TopProducts.class), TTL, () -> {
            long gross = q.totals(v, r.start(), r.end()).gross();
            List<TopProduct> items = q.topProducts(v, r.start(), r.end(), r.from(), r.to(), n).stream()
                    .map(p -> new TopProduct(p.productId(), p.name(), media.product(p.imageKey()), p.sold(), p.revenue(),
                            percent(p.revenue(), gross),
                            p.uniqueVisitors() == 0 ? null : percent(p.orders(), p.uniqueVisitors())))
                    .toList();
            return new TopProducts(items, gross);
        });
    }

    // ---------- 10.2 revenue ----------

    public Revenue revenue(long userId, String range) {
        long v = vendor(userId);
        LocalDate today = ReportRange.today(clock);
        String rr = range == null || range.isBlank() ? "30d" : range;
        return cache.getOrLoad("analytics:vendor:" + v + ":revenue:" + rr + ":" + today, cache.type(Revenue.class), TTL,
                () -> switch (rr) {
                    case "7d", "30d" -> {
                        ReportRange r = ReportRange.lastDays(rr, "7d".equals(rr) ? 7 : 30, today, "");
                        List<Point> pts = days(q.grossSeries(v, r.start(), r.end(), "day"), r.from(), r.to());
                        ReportRange prev = r.previous();
                        yield new Revenue(sum(pts), q.totals(v, prev.start(), prev.end()).gross(), pts);
                    }
                    case "12m" -> {
                        YearMonth last = YearMonth.from(today);
                        YearMonth first = last.minusMonths(11);
                        ReportRange r = new ReportRange(rr, first.atDay(1), last.atEndOfMonth(), "");
                        Map<String, Long> s = q.grossSeries(v, r.start(), r.end(), "month");
                        List<Point> pts = new ArrayList<>();
                        for (YearMonth m = first; !m.isAfter(last); m = m.plusMonths(1)) {
                            pts.add(new Point(m.toString(), s.getOrDefault(m.toString(), 0L)));
                        }
                        yield new Revenue(sum(pts), null, pts);
                    }
                    default -> throw com.genie.common.error.InvalidRequestException.of("range", "ONE_OF", range,
                            "range ∈ 7d, 30d, 12m.");
                });
    }

    // ---------- tiện ích ----------

    private long vendor(long userId) {
        return sellers.current(userId).vendorUserId();
    }

    private static String key(long v, String endpoint, ReportRange r, LocalDate today) {
        return "analytics:vendor:" + v + ":" + endpoint + ":" + r.key() + ":" + r.from() + ":" + r.to() + ":" + today;
    }

    static List<Point> days(Map<String, Long> series, LocalDate from, LocalDate to) {
        List<Point> out = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            out.add(new Point(d.toString(), series.getOrDefault(d.toString(), 0L)));
        }
        return out;
    }

    static List<Point> hours(Map<String, Long> series) {
        List<Point> out = new ArrayList<>();
        for (int h = 0; h < 24; h++) {
            String label = String.format("%02d:00", h);
            out.add(new Point(label, series.getOrDefault(label, 0L)));
        }
        return out;
    }

    private static long sum(List<Point> pts) {
        return pts.stream().mapToLong(Point::value).sum();
    }

    /** {@code part / whole × 100}, 1 chữ số lẻ; {@code whole = 0} → 0. */
    static double percent(long part, long whole) {
        return whole == 0 ? 0.0 : Math.round(part * 1000.0 / whole) / 10.0;
    }
}
