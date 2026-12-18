// Phân tích bán hàng của shop — UC-VND-08 (API_SPEC 10.9; plan C10 Q03.04). Đồng hồ test: 2026-06-08 14:00 giờ VN.
package com.genie.vendor.analytics;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.common.domain.UserRole;
import com.genie.order.cart.CartTestSupport;
import com.genie.support.OrderTestData.Sku;
import com.genie.support.ReportFixtures;
import com.genie.support.ReportFixtures.Line;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

class SellerAnalyticsIT extends CartTestSupport {

    ReportFixtures fx;
    long shop;
    Sku p1;
    Sku p2;

    @BeforeEach
    void fixtures() {
        fx = new ReportFixtures(jdbc);
        shop = data.shop();
        p1 = data.sku(shop, 100_000, 50);
        p2 = data.sku(shop, 300_000, 50);
        long c = customer();
        // kỳ 7 ngày 02/06 – 08/06 (giờ VN)
        long o1 = fx.order(shop, c, "VNPAY", "COMPLETED", at("2026-06-08T09:00"), 30_000,
                new Line(p1.variantId(), 2, 100_000, 10_000, 5_000));
        long o2 = fx.order(shop, c, "COD", "DELIVERING", at("2026-06-05T10:00"), 0,
                new Line(p2.variantId(), 1, 300_000, 15_000, 0));
        long o3 = fx.order(shop, c, "VNPAY", "CANCELLED_BY_VENDOR", at("2026-06-03T17:00"), 0,
                new Line(p1.variantId(), 1, 100_000, 5_000, 0));
        fx.order(shop, c, "VNPAY", "PAID", at("2026-06-02T00:00"), 0,            // biên đầu kỳ — tính
                new Line(p2.variantId(), 1, 70_000, 3_500, 0));
        // kỳ trước 26/05 – 01/06
        fx.order(shop, c, "VNPAY", "COMPLETED", at("2026-05-30T12:00"), 0, new Line(p2.variantId(), 1, 150_000, 7_500, 0));
        fx.order(shop, c, "VNPAY", "COMPLETED", at("2026-06-01T23:59:59"), 0, new Line(p1.variantId(), 1, 50_000, 2_500, 0));
        // không tính: chưa thanh toán / COD chưa xác nhận
        fx.order(shop, c, "VNPAY", "PENDING_PAYMENT", null, 0, new Line(p1.variantId(), 9, 111_000, 0, 0));
        fx.order(shop, c, "COD", "PENDING_PAYMENT", null, 0, new Line(p2.variantId(), 3, 300_000, 0, 0));
        fx.set(o2, "auto_confirmed", true);
        fx.set(o3, "cancelled_by", "VENDOR");
        fx.refund(o1, c, "REFUNDED", 100_000, at("2026-06-08T10:00"), at("2026-06-10T10:00"), "REFUND_NOW",
                at("2026-06-08T11:00"));
        fx.refund(o2, c, "REFUNDED", 50_000, at("2026-06-06T10:00"), at("2026-06-08T10:00"), "CARRIER_FAULT",
                at("2026-06-07T11:00"));
        fx.views(p1.productId(), shop, LocalDate.parse("2026-06-08"), "SEARCH", 100, 40);
        fx.views(p1.productId(), shop, LocalDate.parse("2026-06-07"), "HOME_FEED", 50, 20);
        fx.views(p2.productId(), shop, LocalDate.parse("2026-06-04"), "SHOP_PAGE", 30, 10);
        fx.views(p2.productId(), shop, LocalDate.parse("2026-06-05"), "EXTERNAL_LINK", 20, 10);
        fx.views(p1.productId(), shop, LocalDate.parse("2026-05-30"), "SEARCH", 80, 30);
        // shop khác cùng kỳ — không được lẫn số
        long other = data.shop();
        Sku o = data.sku(other, 999_000, 5);
        fx.order(other, c, "VNPAY", "COMPLETED", at("2026-06-06T10:00"), 0, new Line(o.variantId(), 1, 999_000, 50_000, 0));
        fx.views(o.productId(), other, LocalDate.parse("2026-06-06"), "SEARCH", 500, 400);
    }

    private static OffsetDateTime at(String vnLocal) {
        return OffsetDateTime.parse(vnLocal + "+07:00");
    }

    private ResultActions call(long vendor, String path) throws Exception {
        return mvc.perform(get("/api/v1/seller/analytics/" + path)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.issue(vendor, UserRole.VENDOR, 1L).token()))
                .andExpect(status().isOk());
    }

    @Test
    void overviewMatchesTheHandComputedTable() throws Exception {
        call(shop, "overview?range=7d")
                .andExpect(jsonPath("$.data.period.from").value("2026-06-02"))
                .andExpect(jsonPath("$.data.period.to").value("2026-06-08"))
                .andExpect(jsonPath("$.data.period.comparison_label").value("PREVIOUS_7_DAYS"))
                .andExpect(jsonPath("$.data.revenue.gross").value(670_000))
                .andExpect(jsonPath("$.data.revenue.previous").value(200_000))
                .andExpect(jsonPath("$.data.orders.count").value(4))
                .andExpect(jsonPath("$.data.orders.previous").value(2))
                .andExpect(jsonPath("$.data.visits.count").value(200))
                .andExpect(jsonPath("$.data.visits.previous").value(80))
                .andExpect(jsonPath("$.data.chart.granularity").value("DAY"))
                .andExpect(jsonPath("$.data.chart.points.length()").value(7))
                .andExpect(jsonPath("$.data.chart.points[0].label").value("2026-06-02"))
                .andExpect(jsonPath("$.data.chart.points[0].value").value(70_000))
                .andExpect(jsonPath("$.data.chart.points[1].value").value(100_000))
                .andExpect(jsonPath("$.data.chart.points[2].value").value(0))
                .andExpect(jsonPath("$.data.chart.points[3].value").value(300_000))
                .andExpect(jsonPath("$.data.chart.points[6].value").value(200_000))
                .andExpect(jsonPath("$.data.net_revenue.commission").value(33_500))
                .andExpect(jsonPath("$.data.net_revenue.shop_voucher_cost").value(5_000))
                .andExpect(jsonPath("$.data.net_revenue.net").value(631_500))
                .andExpect(jsonPath("$.data.net_revenue.commission_rate").value(5.0))
                .andExpect(jsonPath("$.data.outcomes.COMPLETED").value(1))
                .andExpect(jsonPath("$.data.outcomes.REJECTED_BY_SHOP").value(1))
                .andExpect(jsonPath("$.data.outcomes.CANCELLED_BY_CUSTOMER").value(0))
                .andExpect(jsonPath("$.data.outcomes.REFUNDED").value(0))
                .andExpect(jsonPath("$.data.outcomes.IN_PROGRESS").value(2))
                .andExpect(jsonPath("$.data.health_30d.lost_disputes").value(1))
                .andExpect(jsonPath("$.data.health_30d.auto_confirmed_orders").value(1));
    }

    @Test
    void todayIsHourlyAndComparesWithYesterday() throws Exception {
        call(shop, "overview?range=today")
                .andExpect(jsonPath("$.data.period.comparison_label").value("PREVIOUS_DAY"))
                .andExpect(jsonPath("$.data.revenue.gross").value(200_000))
                .andExpect(jsonPath("$.data.revenue.previous").value(0))
                .andExpect(jsonPath("$.data.visits.previous").value(50))
                .andExpect(jsonPath("$.data.chart.granularity").value("HOUR"))
                .andExpect(jsonPath("$.data.chart.points.length()").value(24))
                .andExpect(jsonPath("$.data.chart.points[9].label").value("09:00"))
                .andExpect(jsonPath("$.data.chart.points[9].value").value(200_000));
    }

    @Test
    void customRangeAndValidation() throws Exception {
        call(shop, "overview?range=custom&from=2026-05-26&to=2026-06-08")
                .andExpect(jsonPath("$.data.revenue.gross").value(870_000))
                .andExpect(jsonPath("$.data.orders.count").value(6))
                .andExpect(jsonPath("$.data.period.comparison_label").value("PREVIOUS_PERIOD"));
        String token = "Bearer " + jwtService.issue(shop, UserRole.VENDOR, 1L).token();
        mvc.perform(get("/api/v1/seller/analytics/overview?range=custom&from=2026-06-08&to=2026-06-01")
                .header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("GNE-VAL-4220"));
        mvc.perform(get("/api/v1/seller/analytics/overview?range=custom&from=2025-01-01&to=2026-06-08")
                .header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void trafficSourcesAreGroupedIntoFourChannels() throws Exception {
        call(shop, "traffic-sources?range=7d")
                .andExpect(jsonPath("$.data.length()").value(4))
                .andExpect(jsonPath("$.data[0].source").value("SEARCH"))
                .andExpect(jsonPath("$.data[0].visits").value(100))
                .andExpect(jsonPath("$.data[0].share_percent").value(50.0))
                .andExpect(jsonPath("$.data[0].conversion_rate").doesNotExist())
                .andExpect(jsonPath("$.data[1].source").value("HOME"))
                .andExpect(jsonPath("$.data[1].visits").value(80))
                .andExpect(jsonPath("$.data[2].source").value("EXTERNAL"))
                .andExpect(jsonPath("$.data[2].share_percent").value(10.0))
                .andExpect(jsonPath("$.data[3].visits").value(0));
    }

    @Test
    void topProductsRankByRevenueWithShare() throws Exception {
        call(shop, "top-products?range=7d&limit=5")
                .andExpect(jsonPath("$.summary.total_revenue").value(670_000))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].product_id").value(p2.productId()))
                .andExpect(jsonPath("$.data[0].sold").value(2))
                .andExpect(jsonPath("$.data[0].revenue").value(370_000))
                .andExpect(jsonPath("$.data[0].revenue_share_percent").value(55.2))
                .andExpect(jsonPath("$.data[0].conversion_rate").value(10.0))
                .andExpect(jsonPath("$.data[0].image_url").exists())
                .andExpect(jsonPath("$.data[1].product_id").value(p1.productId()))
                .andExpect(jsonPath("$.data[1].sold").value(3))
                .andExpect(jsonPath("$.data[1].revenue_share_percent").value(44.8))
                .andExpect(jsonPath("$.data[1].conversion_rate").value(3.3));
        call(shop, "top-products?range=7d&limit=1").andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void shopWithoutDataGetsZerosAndFullSeries() throws Exception {
        long empty = data.shop();
        call(empty, "overview?range=30d")
                .andExpect(jsonPath("$.data.revenue.gross").value(0))
                .andExpect(jsonPath("$.data.orders.count").value(0))
                .andExpect(jsonPath("$.data.visits.count").value(0))
                .andExpect(jsonPath("$.data.net_revenue.commission_rate").value(0.0))
                .andExpect(jsonPath("$.data.chart.points.length()").value(30))
                .andExpect(jsonPath("$.data.outcomes.IN_PROGRESS").value(0));
        call(empty, "traffic-sources").andExpect(jsonPath("$.data.length()").value(4))
                .andExpect(jsonPath("$.data[0].share_percent").value(0.0));
        call(empty, "top-products").andExpect(jsonPath("$.data.length()").value(0))
                .andExpect(jsonPath("$.summary.total_revenue").value(0));
    }
}
