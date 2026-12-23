// Tổng quan Seller Center — UC-VND-08 b9 (API_SPEC 10.2; plan C10 Q03.04). Đồng hồ test: 2026-06-08 14:00 giờ VN.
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
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

class SellerDashboardIT extends CartTestSupport {

    private static OffsetDateTime at(String vnLocal) {
        return OffsetDateTime.parse(vnLocal + "+07:00");
    }

    private ResultActions call(long vendor, String path) throws Exception {
        return mvc.perform(get("/api/v1/seller/" + path)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.issue(vendor, UserRole.VENDOR, 1L).token()));
    }

    @Test
    void dashboardCountsWorkMoneyOrdersAndProducts() throws Exception {
        ReportFixtures fx = new ReportFixtures(jdbc);
        long shop = data.shop();
        Sku s = data.sku(shop, 100_000, 50);   // PUBLISHED
        data.base().product(shop, "Nháp", "DRAFT", 10_000);
        data.base().product(shop, "Chờ duyệt", "PENDING_APPROVAL", 10_000);
        long c = customer();
        Line one = new Line(s.variantId(), 1, 100_000, 5_000, 0);
        fx.order(shop, c, "COD", "PENDING_PAYMENT", null, 0, one);                       // chờ xác nhận
        fx.order(shop, c, "VNPAY", "PAID", at("2026-06-08T08:00"), 0, one);              // chờ xác nhận
        fx.order(shop, c, "VNPAY", "PREPARING", at("2026-06-07T08:00"), 0, one);         // chờ đóng gói
        long failed = fx.order(shop, c, "VNPAY", "DELIVERY_FAILED", at("2026-06-01T08:00"), 0, one);
        long done = fx.order(shop, c, "VNPAY", "COMPLETED", at("2026-05-20T08:00"), 0, one);
        fx.order(shop, c, "VNPAY", "COMPLETED", at("2026-05-01T08:00"), 0, one);         // 30 ngày trước đó
        fx.refund(done, c, "REQUESTED", 100_000, at("2026-06-07T09:00"), at("2026-06-09T09:00"), null, null);
        fx.refund(failed, c, "REQUESTED", 100_000, at("2026-06-08T09:00"), at("2026-06-10T09:00"), null, null);
        fx.unreadChat(shop, c, 3);
        fx.wallet(shop, 1_000_000, 200_000);
        fx.escrow(failed, shop, "HELD", 100_000, 5_000, 95_000, null);
        long cod = fx.order(shop, c, "COD", "DELIVERING", at("2026-06-06T08:00"), 0, one);
        fx.escrow(cod, shop, "PENDING_FUNDING", 100_000, 5_000, 95_000, null);
        fx.views(s.productId(), shop, LocalDate.parse("2026-06-01"), "SEARCH", 40, 20);
        fx.views(s.productId(), shop, LocalDate.parse("2026-05-02"), "SEARCH", 15, 5);

        // badge trên menu phải bằng "Việc cần làm"
        call(shop, "me").andExpect(status().isOk()).andExpect(jsonPath("$.data.badges.orders_to_confirm").value(2))
                .andExpect(jsonPath("$.data.badges.unread_chats").value(3));
        call(shop, "dashboard").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.as_of").value("2026-06-08"))
                .andExpect(jsonPath("$.data.work_queue.orders_to_confirm").value(2))
                .andExpect(jsonPath("$.data.work_queue.orders_to_prepare").value(1))
                .andExpect(jsonPath("$.data.work_queue.orders_delivery_failed").value(1))
                .andExpect(jsonPath("$.data.work_queue.return_requests.count").value(2))
                .andExpect(jsonPath("$.data.work_queue.return_requests.nearest_deadline_at").exists())
                .andExpect(jsonPath("$.data.work_queue.unread_chats").value(3))
                .andExpect(jsonPath("$.data.money.available").value(800_000))
                .andExpect(jsonPath("$.data.money.pending_withdrawal").value(200_000))
                .andExpect(jsonPath("$.data.money.held").value(95_000))
                .andExpect(jsonPath("$.data.money.cod_pending").value(95_000))
                // 30 ngày 10/05 – 08/06: PAID, PREPARING, DELIVERY_FAILED, COMPLETED 20/05, COD đang giao
                .andExpect(jsonPath("$.data.orders_30d.count").value(5))
                .andExpect(jsonPath("$.data.orders_30d.previous_count").value(1))
                .andExpect(jsonPath("$.data.orders_30d.visits").value(40))
                .andExpect(jsonPath("$.data.orders_30d.previous_visits").value(15))
                .andExpect(jsonPath("$.data.orders_30d.outcomes.COMPLETED").value(1))
                .andExpect(jsonPath("$.data.orders_30d.outcomes.IN_PROGRESS").value(4))
                .andExpect(jsonPath("$.data.products.PUBLISHED").value(1))
                .andExpect(jsonPath("$.data.products.DRAFT").value(1))
                .andExpect(jsonPath("$.data.products.PENDING_APPROVAL").value(1))
                .andExpect(jsonPath("$.data.products.REJECTED").value(0));
    }

    @Test
    void revenueChartHasFullSeries() throws Exception {
        ReportFixtures fx = new ReportFixtures(jdbc);
        long shop = data.shop();
        Sku s = data.sku(shop, 100_000, 50);
        long c = customer();
        fx.order(shop, c, "VNPAY", "COMPLETED", at("2026-06-08T08:00"), 0, new Line(s.variantId(), 2, 100_000, 10_000, 0));
        fx.order(shop, c, "VNPAY", "COMPLETED", at("2026-05-31T08:00"), 0, new Line(s.variantId(), 1, 100_000, 5_000, 0));
        fx.order(shop, c, "VNPAY", "COMPLETED", at("2025-08-15T08:00"), 0, new Line(s.variantId(), 1, 50_000, 2_500, 0));

        call(shop, "analytics/revenue?range=7d").andExpect(jsonPath("$.data.total").value(200_000))
                .andExpect(jsonPath("$.data.previous_total").value(100_000))
                .andExpect(jsonPath("$.data.points.length()").value(7))
                .andExpect(jsonPath("$.data.points[6].label").value("2026-06-08"));
        call(shop, "analytics/revenue?range=30d").andExpect(jsonPath("$.data.total").value(300_000))
                .andExpect(jsonPath("$.data.points.length()").value(30));
        call(shop, "analytics/revenue?range=12m").andExpect(jsonPath("$.data.total").value(350_000))
                .andExpect(jsonPath("$.data.previous_total").doesNotExist())
                .andExpect(jsonPath("$.data.points.length()").value(12))
                .andExpect(jsonPath("$.data.points[0].label").value("2025-07"))
                .andExpect(jsonPath("$.data.points[1].value").value(50_000))
                .andExpect(jsonPath("$.data.points[11].label").value("2026-06"));
        call(shop, "analytics/revenue?range=1y").andExpect(status().isUnprocessableEntity());
    }

    @Test
    void unverifiedShopsAreStoppedByTheKycGate() throws Exception {
        long shop = data.shop();
        jdbc.update("UPDATE vendor_profiles SET kyc_status = 'PENDING' WHERE user_id = ?", shop);
        call(shop, "dashboard").andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("GNE-VND-4031"));
        call(shop, "analytics/overview").andExpect(status().isForbidden());
    }
}
