// Dashboard doanh thu & ký quỹ toàn sàn — UC-ADM-06 (API_SPEC 11.1, 11.2; plan C10 D7, D9, D11–D13, Q04.01)
package com.genie.admin.dashboard.application;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.genie.common.cache.JsonCache;
import com.genie.common.csv.SafeCsv;
import com.genie.common.error.InvalidRequestException;
import com.genie.common.storage.ObjectStorage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tổng hợp bằng {@link AdminDashboardQueries}; cache Redis {@value #TTL_MINUTES} phút khóa {@code dashboard:admin:…}
 * (Redis lỗi → CSDL). {@code /admin/queues} và CSV không cache. Mốc thời gian giờ Việt Nam.
 */
@Service
@Transactional(readOnly = true)
public class AdminDashboardService {

    static final int TTL_MINUTES = 5;
    static final Duration TTL = Duration.ofMinutes(TTL_MINUTES);
    static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    static final int TOP = 8;
    static final int MAX_MONTHS = 24;
    static final String SHOP_MEDIA_BUCKET = "avatar-assets";

    private final AdminDashboardQueries q;
    private final JsonCache cache;
    private final ObjectStorage storage;
    private final Clock clock;

    public AdminDashboardService(AdminDashboardQueries q, JsonCache cache, ObjectStorage storage, Clock clock) {
        this.q = q;
        this.cache = cache;
        this.storage = storage;
        this.clock = clock;
    }

    // ---------- Hình dạng phản hồi (API 11.2) ----------

    public record Compared(long value, long previous) {
    }

    public record Holdings(long escrowHeld, long walletBalances) {
    }

    public record PendingMoney(long payableWithdrawals, long blockedWithdrawals, long codRemittances, long refundsPending,
                               long openDisputes) {
    }

    public record TopShop(long shopId, String name, long gmv) {
    }

    public record Finance(String month, List<String> availableMonths, Compared gmv, Compared commission,
                          Compared voucherCost, long coinCost, long refundAdjustment, long gatewayFee,
                          long netProfit, Holdings holdings,
                          PendingMoney pendingMoney, List<TopShop> topShopsByGmv) {
    }

    public record Point(String label, long value) {
    }

    public record GmvChart(String titleKey, List<Point> points) {
    }

    public record GroupCount(String group, long count) {
    }

    public record TopProduct(long productId, String name, long sold) {
    }

    public record Operations(List<GroupCount> ordersInProgress, List<GroupCount> ordersFinished,
                             List<TopProduct> topProducts) {
    }

    public record ShopRef(long id, String name, String logoUrl) {
    }

    /** {@code gmv = null} (ẩn khỏi JSON) khi người gọi không có {@code VIEW_FINANCE}. */
    public record GrowingShop(ShopRef shop, String categoryName, long soldCount, double ratingAvg, double growthPercent,
                              @JsonInclude(JsonInclude.Include.NON_NULL) Long gmv) {
    }

    // ---------- finance ----------

    public Finance finance(String month) {
        LocalDate today = today();
        YearMonth m = month(month, today);
        return cache.getOrLoad("dashboard:admin:finance:" + m + ":" + today, cache.type(Finance.class), TTL, () -> {
            YearMonth p = m.minusMonths(1);
            long gmv = q.gmv(start(m), end(m));
            long commission = q.commission(start(m), end(m));
            AdminDashboardQueries.Costs cost = q.costs(start(m), end(m));
            AdminDashboardQueries.Costs prevCost = q.costs(start(p), end(p));
            AdminDashboardQueries.Holdings h = q.holdings();
            AdminDashboardQueries.PendingMoney pm = q.pendingMoney();
            return new Finance(m.toString(), availableMonths(today),
                    new Compared(gmv, q.gmv(start(p), end(p))),
                    new Compared(commission, q.commission(start(p), end(p))),
                    new Compared(cost.voucher(), prevCost.voucher()), cost.coin(),
                    cost.refundAdjustment(), cost.gatewayFee(),
                    commission - cost.voucher() - cost.coin() - cost.refundAdjustment() - cost.gatewayFee(),
                    new Holdings(h.escrowHeld(), h.walletBalances()),
                    new PendingMoney(pm.payableWithdrawals(), pm.blockedWithdrawals(), pm.codRemittances(),
                            pm.refundsPending(), pm.openDisputes()),
                    q.topShops(start(m), end(m), TOP).stream().map(s -> new TopShop(s.shopId(), s.name(), s.gmv())).toList());
        });
    }

    // ---------- gmv-chart ----------

    public GmvChart gmvChart(String range, String month) {
        LocalDate today = today();
        YearMonth m = month(month, today);
        String r = range == null || range.isBlank() ? "6m" : range;
        return cache.getOrLoad("dashboard:admin:gmv:" + r + ":" + m + ":" + today, cache.type(GmvChart.class), TTL, () -> {
            LocalDate last = m.equals(YearMonth.from(today)) ? today : m.atEndOfMonth();
            List<Point> pts = new ArrayList<>();
            switch (r) {
                case "7d" -> {
                    LocalDate first = last.minusDays(6);
                    Map<String, Long> s = q.gmvSeries(day(first), day(last.plusDays(1)), "day");
                    for (LocalDate d = first; !d.isAfter(last); d = d.plusDays(1)) {
                        pts.add(new Point(d.toString(), s.getOrDefault(d.toString(), 0L)));
                    }
                    return new GmvChart("LAST_7_DAYS", pts);
                }
                case "weekly" -> {
                    Map<String, Long> s = q.gmvSeries(start(m), day(last.plusDays(1)), "week");
                    LocalDate w = m.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                    for (; !w.isAfter(last); w = w.plusWeeks(1)) {
                        pts.add(new Point(w.toString(), s.getOrDefault(w.toString(), 0L)));
                    }
                    return new GmvChart("WEEKS_IN_MONTH", pts);
                }
                case "6m" -> {
                    YearMonth first = m.minusMonths(5);
                    Map<String, Long> s = q.gmvSeries(start(first), end(m), "month");
                    for (YearMonth x = first; !x.isAfter(m); x = x.plusMonths(1)) {
                        pts.add(new Point(x.toString(), s.getOrDefault(x.toString(), 0L)));
                    }
                    return new GmvChart("LAST_6_MONTHS", pts);
                }
                default -> throw InvalidRequestException.of("range", "ONE_OF", range, "range ∈ 7d, weekly, 6m.");
            }
        });
    }

    // ---------- operations ----------

    public Operations operations() {
        LocalDate today = today();
        return cache.getOrLoad("dashboard:admin:operations:" + today, cache.type(Operations.class), TTL, () -> {
            OffsetDateTime end = day(today.plusDays(1));
            OffsetDateTime start = day(today.minusDays(29));
            return new Operations(groups(q.ordersInProgress()), groups(q.ordersFinished(start, end)),
                    q.topProducts(start, end, TOP).stream().map(p -> new TopProduct(p.productId(), p.name(), p.sold()))
                            .toList());
        });
    }

    // ---------- growing-shops ----------

    public Page<GrowingShop> growingShops(Long categoryId, String search, Integer page, Integer size, boolean withGmv) {
        int pg = page == null ? 1 : page;
        int sz = size == null ? 5 : size;
        if (pg < 1 || sz < 1 || sz > 50) {
            throw InvalidRequestException.of("size", "OUT_OF_RANGE", size, "page ≥ 1, size 1–50.");
        }
        LocalDate today = today();
        OffsetDateTime end = day(today.plusDays(1));
        OffsetDateTime start = day(today.minusDays(29));
        OffsetDateTime prevStart = day(today.minusDays(59));
        String needle = search == null ? "" : search.trim();
        List<AdminDashboardQueries.GrowingRow> rows =
                q.growingShops(prevStart, start, end, categoryId, needle, sz, (pg - 1) * sz);
        long total = q.countGrowingShops(prevStart, start, end, categoryId, needle);
        List<GrowingShop> items = rows.stream().map(r -> new GrowingShop(new ShopRef(r.shopId(), r.name(), logo(r.logo())),
                r.categoryName(), r.sold(), r.rating(), r.growthPercent(), withGmv ? r.gmv() : null)).toList();
        return new PageImpl<>(items, PageRequest.of(pg - 1, sz), total);
    }

    // ---------- queues (11.1) ----------

    /** Chỉ khóa người gọi có quyền (API 11.1). */
    public Map<String, Long> queues(Set<String> permissions) {
        AdminDashboardQueries.Queues x = q.queues();
        Map<String, Long> out = new java.util.LinkedHashMap<>();
        if (permissions.contains("REVIEW_KYC")) {
            out.put("kyc_pending", x.kycPending());
        }
        if (permissions.contains("MANAGE_CATALOG")) {
            out.put("products_pending", x.productsPending());
        }
        if (permissions.contains("HANDLE_DISPUTE")) {
            out.put("disputes_open", x.disputesOpen());
            out.put("carrier_claims_pending", x.carrierClaimsPending());   // hàng thất lạc chờ xác minh (plan sửa sổ cái L04.04)
        }
        if (permissions.contains("PROCESS_PAYOUT")) {
            out.put("withdrawals_pending", x.withdrawalsPending());
            out.put("withdrawals_blocked", x.withdrawalsBlocked());
            out.put("cod_remittances_waiting", x.codRemittancesWaiting());
        }
        return out;
    }

    // ---------- CSV ----------

    public String exportFileName(String month) {
        YearMonth m = month(month, today());
        return "bao-cao-" + m.format(DateTimeFormatter.ofPattern("MM-yyyy")) + ".csv";
    }

    /** CSV các khối của màn (11.2) + chi tiết đơn đã giao trong tháng (đối soát — UC-ADM-06 b4). */
    public void exportCsv(String month, Writer writer) throws IOException {
        YearMonth m = month(month, today());
        Finance f = finance(m.toString());
        GmvChart chart = gmvChart("6m", m.toString());
        Operations ops = operations();
        SafeCsv csv = new SafeCsv(writer).bom();
        csv.row("Báo cáo sàn Genie", "Tháng " + m);
        csv.row();
        csv.row("Chỉ số", "Kỳ này", "Kỳ trước");
        csv.row("Tổng giá trị đơn", f.gmv().value(), f.gmv().previous());
        csv.row("Phí hoa hồng", f.commission().value(), f.commission().previous());
        csv.row("Chi phí voucher sàn và phí ship sàn chịu", f.voucherCost().value(), f.voucherCost().previous());
        csv.row("Chi phí Điểm Genie", f.coinCost(), null);
        csv.row("Khuyến mãi đảo lại khi hoàn tiền", f.refundAdjustment(), null);
        csv.row("Phí cổng thanh toán", f.gatewayFee(), null);
        csv.row("Lợi nhuận ròng", f.netProfit(), null);
        csv.row("Tiền đang giữ của các đơn", f.holdings().escrowHeld(), null);
        csv.row("Số dư ví shop", f.holdings().walletBalances(), null);
        csv.row();
        csv.row("Tổng giá trị đơn 6 tháng", "Giá trị");
        for (Point p : chart.points()) {
            csv.row(p.label(), p.value());
        }
        csv.row();
        csv.row("Shop có tổng giá trị đơn cao nhất", "Mã shop", "Tổng giá trị đơn");
        for (TopShop s : f.topShopsByGmv()) {
            csv.row(s.name(), s.shopId(), s.gmv());
        }
        csv.row();
        csv.row("Trạng thái đơn", "Số đơn");
        for (GroupCount g : ops.ordersInProgress()) {
            csv.row(orderLabel(g.group()), g.count());
        }
        for (GroupCount g : ops.ordersFinished()) {
            csv.row(orderLabel(g.group()) + " (30 ngày)", g.count());
        }
        csv.row();
        csv.row("Sản phẩm bán chạy (30 ngày)", "Mã sản phẩm", "Đã bán");
        for (TopProduct p : ops.topProducts()) {
            csv.row(p.name(), p.productId(), p.sold());
        }
        csv.row();
        csv.row("Chi tiết đơn đã giao", "Shop", "Ngày giao", "Tổng tiền", "Phí hoa hồng", "Giảm giá sàn", "Trạng thái tiền của đơn");
        DateTimeFormatter t = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        q.deliveredOrders(start(m), end(m), o -> {
            try {
                csv.row(o.code(), o.shop(), o.deliveredAt() == null ? null : o.deliveredAt().atZoneSameInstant(VN).format(t),
                        o.grandTotal(), o.commission(), o.platformDiscount(),
                        moneyLabel(o.escrowStatus()));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        csv.flush();
    }

    // ---------- tiện ích ----------

    private LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), VN);
    }

    /** {@code YYYY-MM}, mặc định tháng hiện tại; sai định dạng / tháng tương lai → 422. */
    static YearMonth month(String value, LocalDate today) {
        if (value == null || value.isBlank()) {
            return YearMonth.from(today);
        }
        try {
            YearMonth m = YearMonth.parse(value);
            if (m.isAfter(YearMonth.from(today))) {
                throw InvalidRequestException.of("month", "OUT_OF_RANGE", value, "Không xem được tháng tương lai.");
            }
            return m;
        } catch (DateTimeParseException e) {
            throw InvalidRequestException.of("month", "INVALID_FORMAT", value, "month dạng YYYY-MM.");
        }
    }

    private List<String> availableMonths(LocalDate today) {
        YearMonth now = YearMonth.from(today);
        LocalDate first = q.firstOrderDay();
        YearMonth from = first == null ? now : YearMonth.from(first);
        List<String> out = new ArrayList<>();
        for (YearMonth x = now; !x.isBefore(from) && out.size() < MAX_MONTHS; x = x.minusMonths(1)) {
            out.add(x.toString());
        }
        return out;
    }

    /** Tên nhóm đơn trong CSV: cùng chữ với màn Tổng quan (khóa {@code admin-dashboard.orders.*} ở web). */
    static String orderLabel(String group) {
        return switch (group) {
            case "AWAITING_PAYMENT" -> "Chờ thanh toán";
            case "PAID" -> "Đã thanh toán";
            case "PREPARING" -> "Đang chuẩn bị";
            case "DELIVERING" -> "Đang giao";
            case "DELIVERED" -> "Đã giao";
            case "COMPLETED" -> "Hoàn thành";
            case "CANCELLED" -> "Đã hủy";
            case "RETURNED_REFUNDED" -> "Trả hàng, hoàn tiền";
            default -> group;
        };
    }

    static String moneyLabel(String escrowStatus) {
        return switch (escrowStatus == null ? "" : escrowStatus) {
            case "" -> "";
            case "PENDING_FUNDING" -> "Chờ thu tiền";
            case "HELD" -> "Genie đang giữ";
            case "FROZEN" -> "Đang phong tỏa";
            case "DISPUTED" -> "Đang giữ vì có yêu cầu trả hàng";
            case "RELEASED" -> "Đã về ví shop";
            case "REFUNDED" -> "Đã hoàn cho khách";
            case "CLOSED_UNFUNDED" -> "Đã đóng, chưa thu tiền";
            default -> escrowStatus;
        };
    }

    private static List<GroupCount> groups(Map<String, Long> m) {
        return m.entrySet().stream().map(e -> new GroupCount(e.getKey(), e.getValue())).toList();
    }

    private String logo(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.startsWith("http://") || value.startsWith("https://") ? value : storage.publicUrl(SHOP_MEDIA_BUCKET, value);
    }

    static OffsetDateTime start(YearMonth m) {
        return day(m.atDay(1));
    }

    static OffsetDateTime end(YearMonth m) {
        return day(m.plusMonths(1).atDay(1));
    }

    static OffsetDateTime day(LocalDate d) {
        return d.atStartOfDay(VN).toOffsetDateTime();
    }
}
