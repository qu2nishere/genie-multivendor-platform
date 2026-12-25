package com.genie.order.checkout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.auth.profile.application.UserFacade;
import com.genie.common.security.ClientInfo;
import com.genie.support.OrderTestData.Sku;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/**
 * Shop có chủ bị đình chỉ hoặc chưa xác minh thì không mua được ở mọi lối (UC-ORD-01, UC-ORD-07, UC-CAT-08, UC-ADM-03;
 * plan 2026-12-24 SL01).
 */
class SuspendedShopPurchaseIT extends CheckoutTestSupport {

    @Autowired
    private UserFacade users;

    private void suspend(long vendor) {
        users.suspend(vendor, "FRAUD", null, null, ClientInfo.system());
    }

    private int notices(long customer, String orderCode) {
        return jdbc.queryForObject("SELECT count(*) FROM notifications WHERE user_id = ? AND channel = 'IN_APP' "
                + "AND metadata_json ->> 'event' = 'SHOP_SUSPENDED' AND metadata_json ->> 'order_code' = ?",
                Integer.class, customer, orderCode);
    }

    @Test
    void cartLineOfSuspendedShopIsUnavailableAndComesBackAfterReactivation() throws Exception {
        long u = buyer();
        long shop = data.shop();
        Sku s = data.sku(shop, 100_000, 5);
        long other = data.shop();
        Sku ok = data.sku(other, 50_000, 5);
        addLine(u, s.variantId(), 1);
        addLine(u, ok.variantId(), 1);
        suspend(shop);

        String line = "$.data.shops[*].items[?(@.variant_id == %d)].";
        mvc.perform(get("/api/v1/me/cart").header(HttpHeaders.AUTHORIZATION, auth(u))).andExpect(status().isOk())
                .andExpect(jsonPath(line.formatted(s.variantId()) + "is_available").value(false))
                .andExpect(jsonPath(line.formatted(s.variantId()) + "unavailable_reason").value("PRODUCT_UNAVAILABLE"))
                .andExpect(jsonPath(line.formatted(ok.variantId()) + "is_available").value(true));
        long late = buyer();
        mvc.perform(post("/api/v1/me/cart/items").header(HttpHeaders.AUTHORIZATION, auth(late))
                        .contentType(MediaType.APPLICATION_JSON).content(addBody(s.variantId(), 1)))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("GNE-CAT-4042"));

        users.reactivate(shop, null, ClientInfo.system());
        mvc.perform(get("/api/v1/me/cart").header(HttpHeaders.AUTHORIZATION, auth(u)))
                .andExpect(jsonPath(line.formatted(s.variantId()) + "is_available").value(true));
    }

    @Test
    void placingOrderIsRejectedWithoutHoldingStock() throws Exception {
        long u = buyer();
        long addr = data.address(u, 79, "26740", true);
        long shop = data.shop();
        long other = data.shop();
        Sku s = data.sku(shop, 100_000, 5);
        Sku ok = data.sku(other, 100_000, 5);
        long l1 = addLine(u, s.variantId(), 1);
        long l2 = addLine(u, ok.variantId(), 1);
        suspend(shop);

        place(u, addr, "COD", l1, l2).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("GNE-CAT-4042"))
                .andExpect(jsonPath("$.details.unavailable_cart_item_ids.length()").value(1))
                .andExpect(jsonPath("$.details.unavailable_cart_item_ids[0]").value(l1));
        assertThat(data.reserved(s.variantId())).isZero();
        assertThat(data.reserved(ok.variantId())).isZero();
        assertThat(data.cartLines(u)).isEqualTo(2);
        place(u, addr, "COD", l2).andExpect(status().isCreated());
    }

    @Test
    void hiddenProductIsReportedAsUnavailableNotSoldOut() throws Exception {
        long u = buyer();
        long addr = data.address(u, 79, "26740", true);
        Sku s = data.sku(data.shop(), 100_000, 5);
        long l = addLine(u, s.variantId(), 1);
        data.setProductStatus(s.productId(), "HIDDEN");
        place(u, addr, "COD", l).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("GNE-CAT-4042"))
                .andExpect(jsonPath("$.details.unavailable_cart_item_ids[0]").value(l));
    }

    @Test
    void shopThatLostVerificationCannotSell() throws Exception {
        long u = buyer();
        long addr = data.address(u, 79, "26740", true);
        long shop = data.shop();
        Sku s = data.sku(shop, 100_000, 5);
        long l = addLine(u, s.variantId(), 1);
        jdbc.update("UPDATE vendor_profiles SET kyc_status = 'PENDING' WHERE user_id = ?", shop);
        place(u, addr, "COD", l).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("GNE-CAT-4042"));
    }

    @Test
    void wishlistShowsSuspendedShopAsNotPurchasable() throws Exception {
        long u = buyer();
        long shop = data.shop();
        Sku s = data.sku(shop, 100_000, 5);
        mvc.perform(put("/api/v1/me/wishlist/" + s.productId()).header(HttpHeaders.AUTHORIZATION, auth(u)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/me/wishlist").header(HttpHeaders.AUTHORIZATION, auth(u)))
                .andExpect(jsonPath("$.data[0].is_purchasable").value(true));
        suspend(shop);
        mvc.perform(get("/api/v1/me/wishlist").header(HttpHeaders.AUTHORIZATION, auth(u)))
                .andExpect(jsonPath("$.data[0].is_purchasable").value(false));
    }

    @Test
    void customerWithOrderWaitingIsToldOnceAndCanStillCancel() throws Exception {
        long u = buyer();
        long addr = data.address(u, 79, "26740", true);
        long shop = data.shop();
        long l = addLine(u, data.sku(shop, 100_000, 5).variantId(), 1);
        place(u, addr, "COD", l).andExpect(status().isCreated());
        long order = jdbc.queryForObject("SELECT id FROM orders WHERE customer_id = ?", Long.class, u);
        String code = jdbc.queryForObject("SELECT order_code FROM orders WHERE id = ?", String.class, order);

        suspend(shop);
        waitUntil(() -> notices(u, code) == 1);
        users.reactivate(shop, null, ClientInfo.system());
        suspend(shop);
        Thread.sleep(500);
        assertThat(notices(u, code)).isEqualTo(1);

        mvc.perform(post("/api/v1/me/orders/" + order + "/cancel").header(HttpHeaders.AUTHORIZATION, auth(u))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason_code\":\"CHANGE_OF_MIND\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("CANCELLED"));
    }

    private static void waitUntil(java.util.function.BooleanSupplier ok) throws InterruptedException {
        for (int i = 0; i < 50 && !ok.getAsBoolean(); i++) {
            Thread.sleep(100);
        }
        assertThat(ok.getAsBoolean()).isTrue();
    }
}
