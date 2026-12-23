package com.genie.order.checkout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.common.domain.UserRole;
import com.genie.common.security.JwtService;
import com.genie.support.OrderTestData.Sku;
import com.genie.support.TestDataBuilder;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** Hoa hồng riêng của shop: đặt, đổi, bỏ và tác động lên đơn (API 11.8; policy hoa hồng; plan 2026-12-23 rà soát F05). */
class ShopCommissionIT extends CheckoutTestSupport {

    @Autowired
    JwtService jwt;

    private String admin() {
        Long id = jdbc.queryForObject("SELECT id FROM users WHERE email = 'yen.dh@genie.example'", Long.class);
        return "Bearer " + jwt.issue(id, UserRole.ADMIN, 1L).token();
    }

    private long shopId(long vendor) {
        return jdbc.queryForObject("SELECT id FROM vendor_profiles WHERE user_id = ?", Long.class, vendor);
    }

    private ResultActions change(String token, long shopId, String body) throws Exception {
        return mvc.perform(patch("/api/v1/admin/shops/" + shopId + "/commission").header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private int logs(long shopId) {
        return jdbc.queryForObject("SELECT count(*) FROM system_logs WHERE action_type = 'COMMISSION_UPDATED' "
                + "AND details::jsonb ->> 'scope' = 'SHOP' AND reference_id = ?", Integer.class, String.valueOf(shopId));
    }

    /** Đặt một đơn 200.000₫, trả tỷ lệ chụp vào dòng đơn. */
    private BigDecimal orderRate(long u, long addr, Sku sku) throws Exception {
        place(u, addr, "COD", addLine(u, sku.variantId(), 1)).andExpect(status().isCreated());
        return jdbc.queryForObject("SELECT commission_rate FROM order_items WHERE product_variant_id = ? "
                + "ORDER BY id DESC LIMIT 1", BigDecimal.class, sku.variantId());
    }

    @Test
    void newRateAppliesToLaterOrdersOnlyAndClearingFallsBackToTheCategory() throws Exception {
        long u = buyer();
        long addr = data.address(u, 79, "26740", true);
        long vendor = data.shop();
        data.pickup(vendor, 79, "26740");
        Sku sku = data.sku(vendor, 200_000, 10);
        long id = shopId(vendor);
        String admin = admin();

        assertThat(orderRate(u, addr, sku)).isEqualByComparingTo("0.05");
        long firstItem = jdbc.queryForObject("SELECT max(id) FROM order_items WHERE product_variant_id = ?", Long.class,
                sku.variantId());

        change(admin, id, "{\"rate\":2.5,\"reason\":\"Ưu đãi quý 1\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.shop_id").value(id)).andExpect(jsonPath("$.data.rate").value(2.5));
        assertThat(orderRate(u, addr, sku)).isEqualByComparingTo("0.025");
        assertThat(jdbc.queryForObject("SELECT commission_amount FROM order_items WHERE id = ?", BigDecimal.class, firstItem))
                .isEqualByComparingTo("10000");   // đơn cũ giữ 5%

        String log = jdbc.queryForObject("SELECT details FROM system_logs WHERE action_type = 'COMMISSION_UPDATED' "
                + "AND reference_id = ?", String.class, String.valueOf(id));
        assertThat(log).contains("\"scope\":\"SHOP\"", "Ưu đãi quý 1", "\"to\":2.5");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE user_id = ? AND type = 'SYSTEM_ALERT' "
                + "AND body LIKE '%2,5%'", Integer.class, vendor)).isEqualTo(1);

        change(admin, id, "{\"rate\":2.50,\"reason\":\"gửi lại\"}").andExpect(status().isOk());
        assertThat(logs(id)).isEqualTo(1);   // không đổi → không ghi, không báo

        change(admin, id, "{\"rate\":null,\"reason\":\"Hết ưu đãi\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rate").doesNotExist());
        assertThat(orderRate(u, addr, sku)).isEqualByComparingTo("0.05");
        assertThat(logs(id)).isEqualTo(2);
    }

    @Test
    void rejectsBadInputAndMissingPermission() throws Exception {
        long id = shopId(data.shop());
        String admin = admin();
        for (String body : List.of("{\"rate\":8.01,\"reason\":\"x\"}", "{\"rate\":-1,\"reason\":\"x\"}",
                "{\"rate\":3.123,\"reason\":\"x\"}", "{\"rate\":\"3\",\"reason\":\"x\"}", "{\"reason\":\"x\"}",
                "{\"rate\":3}", "{\"rate\":3,\"reason\":\"  \"}", "{\"rate\":3,\"reason\":\"" + "a".repeat(301) + "\"}")) {
            change(admin, id, body).andExpect(status().isUnprocessableEntity());
        }
        change(admin, id, "{\"rate\":0,\"reason\":\"Mở shop\"}").andExpect(status().isOk());
        change(admin, 999_999_999L, "{\"rate\":3,\"reason\":\"x\"}").andExpect(status().isNotFound());
        change(auth(buyer()), id, "{\"rate\":3,\"reason\":\"x\"}").andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/shop-commissions").header(HttpHeaders.AUTHORIZATION, auth(buyer())))
                .andExpect(status().isForbidden());
        assertThat(logs(id)).isEqualTo(1);
    }

    @Test
    void listsNegotiatedShopsAndSearchesAllVerifiedOnes() throws Exception {
        String w = TestDataBuilder.uniqueWord();
        long id = shopId(data.shop());
        jdbc.update("UPDATE vendor_profiles SET shop_name = ? WHERE id = ?", "Tiệm 100%_" + w, id);
        String admin = admin();
        mvc.perform(get("/api/v1/admin/shop-commissions").param("q", w).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].shop_id").value(id))
                .andExpect(jsonPath("$.pagination.total_items").value(1));
        // % và _ là chữ thường, không phải ký tự đại diện
        mvc.perform(get("/api/v1/admin/shop-commissions").param("q", "%_" + w).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(jsonPath("$.data.length()").value(1));
        mvc.perform(get("/api/v1/admin/shop-commissions").param("q", "%%").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(jsonPath("$.data.length()").value(0));
        mvc.perform(get("/api/v1/admin/shop-commissions").param("q", "a").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isUnprocessableEntity());

        String mine = "$.data[?(@.shop_id == " + id + ")].rate";
        mvc.perform(get("/api/v1/admin/shop-commissions").param("size", "50").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(jsonPath(mine).isEmpty());
        change(admin, id, "{\"rate\":3,\"reason\":\"x\"}").andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/shop-commissions").param("size", "50").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(jsonPath(mine).value(3.0));
    }

    /** Hai người sửa cùng lúc: thao tác sau thấy giá trị của thao tác trước (chuỗi from → to liền nhau). */
    @Test
    void concurrentChangesAreSerialized() throws Exception {
        long id = shopId(data.shop());
        String admin = admin();
        List<Callable<Integer>> jobs = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            String body = "{\"rate\":" + i + ",\"reason\":\"lần " + i + "\"}";
            jobs.add(() -> change(admin, id, body).andReturn().getResponse().getStatus());
        }
        try (var pool = Executors.newFixedThreadPool(6)) {
            for (Future<Integer> f : pool.invokeAll(jobs)) assertThat(f.get()).isEqualTo(200);
        }
        List<String> from = jdbc.queryForList("SELECT coalesce(details::jsonb ->> 'from', '-') FROM system_logs "
                + "WHERE action_type = 'COMMISSION_UPDATED' AND reference_id = ?", String.class, String.valueOf(id));
        assertThat(from).hasSize(6).doesNotHaveDuplicates();
    }
}
