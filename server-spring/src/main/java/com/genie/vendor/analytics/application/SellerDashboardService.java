// Tổng quan Seller Center — UC-VND-08 b9 (API_SPEC 10.2 GET /seller/dashboard; plan C10 D5, D11, D13, Q03.03)
package com.genie.vendor.analytics.application;

import com.genie.common.cache.JsonCache;
import com.genie.vendor.shop.application.SellerContext;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Khối "Việc cần làm", "Tiền của shop" và "Sản phẩm" đọc mới mỗi lần (web làm mới 60 giây); khối "Đơn 30 ngày qua" cache
 * {@link SellerAnalyticsService#TTL_MINUTES} phút như các báo cáo khác.
 */
@Service
@Transactional(readOnly = true)
public class SellerDashboardService {

    private final SellerReportQueries q;
    private final SellerContext sellers;
    private final JsonCache cache;
    private final Clock clock;

    public SellerDashboardService(SellerReportQueries q, SellerContext sellers, JsonCache cache, Clock clock) {
        this.q = q;
        this.sellers = sellers;
        this.cache = cache;
        this.clock = clock;
    }

    public record ReturnRequests(long count, OffsetDateTime nearestDeadlineAt) {
    }

    public record WorkQueue(long ordersToConfirm, long ordersToPrepare, long ordersOverdue, long ordersDeliveryFailed,
                            ReturnRequests returnRequests, long unreadChats) {
    }

    public record Money(long available, long held, long pendingWithdrawal, long codPending) {
    }

    public record Orders30d(long count, long previousCount, long visits, long previousVisits, Map<String, Long> outcomes) {
    }

    public record Dashboard(String asOf, WorkQueue workQueue, Money money,
                            @com.fasterxml.jackson.annotation.JsonProperty("orders_30d") Orders30d orders30d, Map<String, Long> products) {
    }

    public Dashboard get(long userId) {
        long v = sellers.current(userId).vendorUserId();
        LocalDate today = ReportRange.today(clock);
        SellerReportQueries.WorkQueue w = q.workQueue(v, OffsetDateTime.now(clock));
        SellerReportQueries.Money m = q.money(v);
        Orders30d orders = cache.getOrLoad("analytics:vendor:" + v + ":orders30d:" + today, cache.type(Orders30d.class),
                SellerAnalyticsService.TTL, () -> {
                    ReportRange r = ReportRange.lastDays("30d", 30, today, "PREVIOUS_30_DAYS");
                    ReportRange p = r.previous();
                    return new Orders30d(q.totals(v, r.start(), r.end()).orders(), q.totals(v, p.start(), p.end()).orders(),
                            q.visits(v, r.from(), r.to()).views(), q.visits(v, p.from(), p.to()).views(),
                            q.outcomes(v, r.start(), r.end()));
                });
        return new Dashboard(today.toString(),
                new WorkQueue(w.toConfirm(), w.toPrepare(), w.overdue(), w.deliveryFailed(),
                        new ReturnRequests(w.returnRequests(), w.nearestReturnDeadline()), w.unreadChats()),
                new Money(m.available(), m.held(), m.pendingWithdrawal(), m.codPending()),
                orders, q.productCounts(v));
    }
}
