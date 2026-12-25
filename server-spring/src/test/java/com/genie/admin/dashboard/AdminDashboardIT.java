// Dashboard sàn — UC-ADM-06 (API_SPEC 11.1, 11.2; plan C10 Q04.03). Đồng hồ đặt về 2021-03-20 14:00 giờ VN để tháng
// báo cáo chỉ có dữ liệu của test (CSDL test dùng chung giữa các IT).
package com.genie.admin.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.common.domain.UserRole;
import com.genie.order.cart.CartTestSupport;
import com.genie.support.OrderTestData.Sku;
import com.genie.support.ReportFixtures;
import com.genie.support.ReportFixtures.Line;
import com.genie.support.TestDataBuilder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

class AdminDashboardIT extends CartTestSupport {

    static final String LEDGER_REF = "RPT-C10-2021";

    ReportFixtures fx;
    long shop1;
    long shop2;
    long orderA;
    String word;
    long parentCategory;

    private static OffsetDateTime at(String vnLocal) {
        return OffsetDateTime.parse(vnLocal + "+07:00");
    }

    @BeforeEach
    void fixtures() {
        clock.set(Instant.parse("2021-03-20T07:00:00Z"));
        Set<String> keys = redis.keys("cache:dashboard:admin:*");
        if (keys != null && !keys.isEmpty()) {
            redis.delete(keys);
        }
        // các lần chạy trước của lớp này đã để lại đơn tháng 01–03/2021 → dọn để số tháng luôn đúng
        jdbc.update("DELETE FROM escrow_ledgers WHERE order_id IN (SELECT id FROM orders WHERE delivered_at < '2021-04-01' "
                + "AND delivered_at >= '2021-01-01')");
        jdbc.update("DELETE FROM order_items WHERE order_id IN (SELECT id FROM orders WHERE delivered_at < '2021-04-01' "
                + "AND delivered_at >= '2021-01-01')");
        jdbc.update("DELETE FROM orders WHERE delivered_at < '2021-04-01' AND delivered_at >= '2021-01-01'");
        fx = new ReportFixtures(jdbc);
        word = TestDataBuilder.uniqueWord();
        shop1 = data.shop();
        shop2 = data.shop();
        parentCategory = data.base().category("Ngành cha " + word, null);
        long child = data.base().category("Ngành con " + word, parentCategory);
        jdbc.update("UPDATE vendor_profiles SET shop_name = ?, rating_avg = 4.5 WHERE user_id = ?", "Cửa hàng Đèn Lồng " + word,
                shop1);
        jdbc.update("UPDATE vendor_profiles SET shop_name = ?, category_id = ? WHERE user_id = ?", "Shop Gốm " + word, child,
                shop2);
        Sku s1 = data.sku(shop1, 100_000, 50);
        Sku s2 = data.sku(shop2, 100_000, 50);
        long c = customer();
        orderA = delivered(shop1, c, "VNPAY", "COMPLETED", "2021-03-05T10:00", new Line(s1.variantId(), 2, 500_000, 50_000, 0));
        delivered(shop1, c, "COD", "PAID", "2021-03-10T10:00", new Line(s1.variantId(), 1, 200_000, 10_000, 0));
        long orderC = delivered(shop2, c, "VNPAY", "COMPLETED", "2021-02-15T10:00",
                new Line(s2.variantId(), 1, 500_000, 25_000, 0));
        delivered(shop2, c, "VNPAY", "DELIVERED", "2021-03-01T10:00", new Line(s2.variantId(), 3, 250_000, 30_000, 0));
        long cancelled = fx.order(shop2, c, "VNPAY", "CANCELLED", at("2021-03-02T10:00"), 0,
                new Line(s2.variantId(), 1, 9_000_000, 0, 0));
        fx.set(cancelled, "cancelled_at", at("2021-03-02T11:00"));
        fx.escrow(orderA, shop1, "RELEASED", 1_000_000, 50_000, 950_000, at("2021-03-12T10:00"));
        fx.escrow(orderC, shop2, "RELEASED", 500_000, 25_000, 475_000, at("2021-02-20T10:00"));
        // sổ cái chỉ ghi thêm (trigger chặn DELETE) → bút toán mẫu ghi một lần cho cả lần chạy
        if (jdbc.queryForObject("SELECT count(*) FROM financial_ledger WHERE reference_id = ?", Long.class, LEDGER_REF) > 0) {
            return;
        }
        ledger("PLATFORM_VOUCHER", "MARKETING_EXPENSE", 20_000, 0, "2021-03-05T10:00");
        ledger("FREESHIP_COST", "MARKETING_EXPENSE", 15_000, 0, "2021-03-05T10:00");
        ledger("COIN_COST", "MARKETING_EXPENSE", 5_000, 0, "2021-03-06T10:00");
        ledger("GATEWAY_FEE", "GATEWAY_FEE_EXPENSE", 3_000, 0, "2021-03-07T10:00");
        ledger("REFUND", "GATEWAY_FEE_EXPENSE", 0, 1_000, "2021-03-08T10:00");
        ledger("REFUND", "MARKETING_EXPENSE", 0, 6_000, "2021-03-09T10:00");   // hoàn tiền: đảo voucher sàn + Điểm
        ledger("PLATFORM_VOUCHER", "MARKETING_EXPENSE", 7_000, 0, "2021-02-10T10:00");
    }

    private long delivered(long shop, long customer, String method, String status, String deliveredAt, Line line) {
        long id = fx.order(shop, customer, method, status, at(deliveredAt).minusDays(3), 0, line);
        fx.set(id, "delivered_at", at(deliveredAt));
        return id;
    }

    private void ledger(String event, String account, long debit, long credit, String when) {
        jdbc.update("INSERT INTO financial_ledger (event_type, reference_id, account, debit, credit, balance_after, created_at) "
                + "VALUES (?, ?, ?, ?, ?, coalesce((SELECT balance_after FROM financial_ledger WHERE account = ? "
                + "ORDER BY seq DESC LIMIT 1), 0) + ? - ?, ?)", event, LEDGER_REF, account, debit, credit, account, debit, credit,
                ReportFixtures.ts(at(when)));
    }

    private String staff(String... permissions) {
        long id = customer();
        jdbc.update("UPDATE users SET role = 'STAFF' WHERE id = ?", id);
        jdbc.update("INSERT INTO admin_profiles (user_id, full_name, is_active_moderator, staff_title, created_at, updated_at) "
                + "VALUES (?, 'Nhân viên báo cáo', FALSE, NULL, now(), now())", id);
        Long admin = jdbc.queryForObject("SELECT id FROM users WHERE email = 'yen.dh@genie.example'", Long.class);
        for (String p : permissions) {
            jdbc.update("INSERT INTO staff_permissions (staff_user_id, permission, granted_by_admin_id, granted_at) "
                    + "VALUES (?, ?, ?, now())", id, p, admin);
        }
        return "Bearer " + jwtService.issue(id, UserRole.STAFF, 1L).token();
    }

    private ResultActions call(String token, String path) throws Exception {
        return mvc.perform(get("/api/v1/admin/" + path).header(HttpHeaders.AUTHORIZATION, token));
    }

    @Test
    void financeCardsMatchTheHandComputedMonth() throws Exception {
        call(staff("VIEW_FINANCE"), "dashboard/finance").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.month").value("2021-03"))
                .andExpect(jsonPath("$.data.available_months[0]").value("2021-03"))
                // 1.000.000 + 200.000 (COD đã đối soát) + 750.000; đơn hủy không tính
                .andExpect(jsonPath("$.data.gmv.value").value(1_950_000))
                .andExpect(jsonPath("$.data.gmv.previous").value(500_000))
                .andExpect(jsonPath("$.data.commission.value").value(50_000))
                .andExpect(jsonPath("$.data.commission.previous").value(25_000))
                .andExpect(jsonPath("$.data.voucher_cost.value").value(35_000))
                .andExpect(jsonPath("$.data.voucher_cost.previous").value(7_000))
                .andExpect(jsonPath("$.data.coin_cost").value(5_000))
                .andExpect(jsonPath("$.data.gateway_fee").value(2_000))
                .andExpect(jsonPath("$.data.refund_adjustment").value(-6_000))
                .andExpect(jsonPath("$.data.net_profit").value(14_000))
                .andExpect(jsonPath("$.data.holdings.escrow_held").exists())
                .andExpect(jsonPath("$.data.pending_money.open_disputes").exists())
                .andExpect(jsonPath("$.data.top_shops_by_gmv[0].name").value("Cửa hàng Đèn Lồng " + word))
                .andExpect(jsonPath("$.data.top_shops_by_gmv[0].gmv").value(1_200_000))
                .andExpect(jsonPath("$.data.top_shops_by_gmv[1].gmv").value(750_000));
        call(staff("VIEW_FINANCE"), "dashboard/finance?month=2021-02")
                .andExpect(jsonPath("$.data.gmv.value").value(500_000))
                .andExpect(jsonPath("$.data.net_profit").value(18_000));
    }

    @Test
    void gmvChartHasFullSeriesForEachRange() throws Exception {
        String token = staff("VIEW_FINANCE");
        call(token, "dashboard/gmv-chart?range=6m").andExpect(jsonPath("$.data.title_key").value("LAST_6_MONTHS"))
                .andExpect(jsonPath("$.data.points.length()").value(6))
                .andExpect(jsonPath("$.data.points[0].label").value("2020-10"))
                .andExpect(jsonPath("$.data.points[4].value").value(500_000))
                .andExpect(jsonPath("$.data.points[5].value").value(1_950_000));
        call(token, "dashboard/gmv-chart?range=weekly").andExpect(jsonPath("$.data.title_key").value("WEEKS_IN_MONTH"))
                .andExpect(jsonPath("$.data.points.length()").value(3))
                .andExpect(jsonPath("$.data.points[0].label").value("2021-03-01"))
                .andExpect(jsonPath("$.data.points[0].value").value(1_750_000))
                .andExpect(jsonPath("$.data.points[1].value").value(200_000))
                .andExpect(jsonPath("$.data.points[2].value").value(0));
        call(token, "dashboard/gmv-chart?range=7d&month=2021-03").andExpect(jsonPath("$.data.points.length()").value(7))
                .andExpect(jsonPath("$.data.points[6].label").value("2021-03-20"));
        call(token, "dashboard/gmv-chart?range=1y").andExpect(status().isUnprocessableEntity());
        call(token, "dashboard/finance?month=2099-01").andExpect(status().isUnprocessableEntity());
        call(token, "dashboard/finance?month=03-2021").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("GNE-VAL-4220"));
    }

    @Test
    void growingShopsFilterByCategoryTreeAndUnaccentedName() throws Exception {
        String dashboardOnly = staff("VIEW_DASHBOARD");
        call(dashboardOnly, "dashboard/growing-shops?q=den long " + word).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].shop.name").value("Cửa hàng Đèn Lồng " + word))
                .andExpect(jsonPath("$.data[0].growth_percent").value(100.0))
                .andExpect(jsonPath("$.data[0].sold_count").value(3))
                .andExpect(jsonPath("$.data[0].rating_avg").value(4.5))
                .andExpect(jsonPath("$.data[0].gmv").doesNotExist())
                .andExpect(jsonPath("$.pagination.total_items").value(1));
        call(staff("VIEW_DASHBOARD", "VIEW_FINANCE"), "dashboard/growing-shops?category_id=" + parentCategory)
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].shop.name").value("Shop Gốm " + word))
                .andExpect(jsonPath("$.data[0].category_name").value("Ngành con " + word))
                .andExpect(jsonPath("$.data[0].growth_percent").value(50.0))
                .andExpect(jsonPath("$.data[0].gmv").value(750_000));
        call(dashboardOnly, "dashboard/growing-shops?size=0").andExpect(status().isUnprocessableEntity());
    }

    @Test
    void permissionsSplitMoneyFromOperations() throws Exception {
        String dashboardOnly = staff("VIEW_DASHBOARD");
        call(dashboardOnly, "dashboard/finance").andExpect(status().isForbidden());
        call(dashboardOnly, "dashboard/gmv-chart").andExpect(status().isForbidden());
        call(dashboardOnly, "dashboard/export").andExpect(status().isForbidden());
        call(dashboardOnly, "dashboard/operations").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orders_in_progress.length()").value(5))
                .andExpect(jsonPath("$.data.orders_in_progress[0].group").value("AWAITING_PAYMENT"))
                .andExpect(jsonPath("$.data.orders_finished.length()").value(3))
                .andExpect(jsonPath("$.data.orders_finished[1].group").value("CANCELLED"))
                .andExpect(jsonPath("$.data.top_products").isArray());
        call(staff("VIEW_FINANCE"), "dashboard/operations").andExpect(status().isForbidden());
        call("Bearer " + jwtService.issue(customer(), UserRole.CUSTOMER, 1L).token(), "queues")
                .andExpect(status().isForbidden());
    }

    @Test
    void queuesOnlyShowKeysTheStaffCanAct() throws Exception {
        call(staff("REVIEW_KYC"), "queues").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.kyc_pending").isNumber())
                .andExpect(jsonPath("$.data.withdrawals_pending").doesNotExist())
                .andExpect(jsonPath("$.data.products_pending").doesNotExist());
        call(staff("PROCESS_PAYOUT", "HANDLE_DISPUTE"), "queues")
                .andExpect(jsonPath("$.data.withdrawals_pending").isNumber())
                .andExpect(jsonPath("$.data.withdrawals_blocked").isNumber())
                .andExpect(jsonPath("$.data.cod_remittances_waiting").isNumber())
                .andExpect(jsonPath("$.data.disputes_open").isNumber())
                .andExpect(jsonPath("$.data.kyc_pending").doesNotExist());
    }

    @Test
    void csvExportHasSectionsAndDeliveredOrders() throws Exception {
        var res = call(staff("VIEW_FINANCE"), "dashboard/export?month=2021-03").andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString("bao-cao-03-2021.csv")))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(res).startsWith("\uFEFF").contains("Tổng giá trị đơn,1950000,500000").contains("Khuyến mãi đảo lại khi hoàn tiền,-6000")
                .contains("Lợi nhuận ròng,14000").doesNotContain("HELD", "RELEASED", "PENDING_FUNDING", "AWAITING_PAYMENT", "GMV")
                .contains(fx.code(orderA)).contains("Cửa hàng Đèn Lồng " + word).doesNotContain("9000000");
    }
}
