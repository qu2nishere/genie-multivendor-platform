package com.genie.vendor.analytics.api;

import com.genie.common.api.ApiListResponse;
import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.security.AuthUser;
import com.genie.common.security.CurrentUser;
import com.genie.vendor.analytics.application.SellerAnalyticsService;
import com.genie.vendor.analytics.application.SellerDashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import java.util.List;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tổng quan + Phân tích bán hàng của shop — UC-VND-08 (API_SPEC 10.2, 10.9). Chỉ shop {@code VERIFIED} (cổng KYC). Khối
 * Cảm xúc {@code /seller/analytics/sentiment} thuộc C7 ({@code social}).
 */
@RestController
@RequestMapping("/api/v1/seller")
public class SellerAnalyticsController {

    private final SellerDashboardService dashboard;
    private final SellerAnalyticsService analytics;
    private final ApiResponseFactory responses;

    public SellerAnalyticsController(SellerDashboardService dashboard, SellerAnalyticsService analytics,
                                     ApiResponseFactory responses) {
        this.dashboard = dashboard;
        this.analytics = analytics;
        this.responses = responses;
    }

    @Operation(summary = "UC-VND-08 — Tổng quan Seller Center",
            description = "Việc cần làm, tiền của shop, đơn 30 ngày (+ kỳ trước, lượt truy cập, kết quả đơn), số sản phẩm.")
    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<SellerDashboardService.Dashboard>> dashboard(@CurrentUser AuthUser me) {
        return noStore(dashboard.get(me.id()));
    }

    @Operation(summary = "UC-VND-08 — Biểu đồ doanh thu (7 ngày / 30 ngày / 12 tháng)")
    @GetMapping("/analytics/revenue")
    public ResponseEntity<ApiResponse<SellerAnalyticsService.Revenue>> revenue(
            @CurrentUser AuthUser me, @Parameter(description = "7d, 30d, 12m") @RequestParam(required = false) String range) {
        return noStore(analytics.revenue(me.id(), range));
    }

    @Operation(summary = "UC-VND-08 — Phân tích bán hàng: KPI, biểu đồ, tiền thực về, kết quả đơn, sức khỏe shop",
            description = "range ∈ today, 7d, 30d, custom (from, to YYYY-MM-DD ≤ 365 ngày); so với kỳ liền trước. "
                    + "Sai tham số → 422 GNE-VAL-4220.")
    @GetMapping("/analytics/overview")
    public ResponseEntity<ApiResponse<SellerAnalyticsService.Overview>> overview(
            @CurrentUser AuthUser me, @RequestParam(required = false) String range,
            @RequestParam(required = false) String from, @RequestParam(required = false) String to) {
        return noStore(analytics.overview(me.id(), range, from, to));
    }

    @Operation(summary = "UC-VND-08 — Nguồn truy cập")
    @GetMapping("/analytics/traffic-sources")
    public ResponseEntity<ApiResponse<List<SellerAnalyticsService.TrafficSource>>> trafficSources(
            @CurrentUser AuthUser me, @RequestParam(required = false) String range,
            @RequestParam(required = false) String from, @RequestParam(required = false) String to) {
        return noStore(analytics.trafficSources(me.id(), range, from, to));
    }

    @Operation(summary = "UC-VND-08 — Sản phẩm bán chạy + tỉ lệ đóng góp doanh thu",
            description = "summary.total_revenue = doanh thu gộp của kỳ.")
    @GetMapping("/analytics/top-products")
    public ResponseEntity<ApiListResponse<SellerAnalyticsService.TopProduct>> topProducts(
            @CurrentUser AuthUser me, @RequestParam(required = false) String range,
            @RequestParam(required = false) String from, @RequestParam(required = false) String to,
            @RequestParam(required = false) Integer limit) {
        SellerAnalyticsService.TopProducts t = analytics.topProducts(me.id(), range, from, to, limit);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new ApiListResponse<>("SUCCESS", 200, "OK",
                t.items(), null, Map.of("total_revenue", t.totalRevenue()), responses.meta()));
    }

    private <T> ResponseEntity<ApiResponse<T>> noStore(T data) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.body(data));
    }
}
