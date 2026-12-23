package com.genie.promotion.stacking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.catalog.search.application.ProductSearchSqlBuilder;
import com.genie.order.reservation.application.ExpiredSessionSweeper;
import com.genie.support.OrderTestData.Sku;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Voucher 3 tầng + Điểm khi xem trước / đặt hàng / hoàn (plan C6 X03.04, X04.04, X05.03 — UC-PRO-04, UC-PRO-10).
 * Giỏ chuẩn: shop A (cùng tỉnh, ship 15k) 2 × 200k; shop B (khác tỉnh, ship 30k) 1 × 150k.
 */
class CheckoutPromotionIT extends PromotionCheckoutTestSupport {

    @Autowired
    private ExpiredSessionSweeper sweeper;
    @Autowired
    private org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate named;

    private record Cart(long user, long address, long vendorA, long vendorB, long shopA, long shopB, long lineA,
                        long lineB) {
    }

    private Cart cart() throws Exception {
        long u = customer();
        long addr = data.address(u, 79, "26740", true);
        long a = data.shop();
        data.pickup(a, 79, "26740");
        long b = data.shop();
        data.pickup(b, 1, "00001");
        Sku sa = data.sku(a, 200_000, 20);
        Sku sb = data.sku(b, 150_000, 20);
        return new Cart(u, addr, a, b, data.base().shopIdOf(a), data.base().shopIdOf(b), addLine(u, sa.variantId(), 2),
                addLine(u, sb.variantId(), 1));
    }

    private String body(Cart c, String vouchers, boolean coins, String extra) {
        return "{\"cart_item_ids\":" + ids(c.lineA(), c.lineB()) + ",\"address_id\":" + c.address() + ",\"vouchers\":"
                + vouchers + ",\"use_coins\":" + coins + extra + "}";
    }

    @Test
    void previewAppliesShopPlatformFreeshipAndCoins() throws Exception {
        Cart c = cart();
        long shopV = shopFixed(c.vendorA(), 50_000);
        long platV = platformFixed(30_000, 100);
        long shipV = freeship(30_000L);
        coins(c.user(), 1_000);

        previewBody(c.user(), body(c, vouchers(platV, shipV, c.shopA(), shopV), true, ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summary.subtotal").value(550_000))
                .andExpect(jsonPath("$.data.summary.shipping_total").value(45_000))
                .andExpect(jsonPath("$.data.summary.shop_discount").value(50_000))
                .andExpect(jsonPath("$.data.summary.platform_discount").value(30_000))
                .andExpect(jsonPath("$.data.summary.freeship_discount").value(30_000))
                .andExpect(jsonPath("$.data.summary.coin_discount").value(1_000))
                .andExpect(jsonPath("$.data.summary.grand_total").value(484_000))
                .andExpect(jsonPath("$.data.vouchers_applied.platform.id").value((int) platV))
                .andExpect(jsonPath("$.data.vouchers_applied.freeship.discount").value(30_000))
                .andExpect(jsonPath("$.data.coins.balance").value(1_000))
                .andExpect(jsonPath("$.data.coins.max_usable").value(235_000))
                .andExpect(jsonPath("$.data.shops[?(@.shop.id == %d)].shop_voucher.id".formatted(c.shopA())).value(
                        (int) shopV))
                .andExpect(jsonPath("$.data.shops[?(@.shop.id == %d)].platform_discount".formatted(c.shopA()))
                        .value(21_000))
                .andExpect(jsonPath("$.data.shops[?(@.shop.id == %d)].freeship_discount".formatted(c.shopB()))
                        .value(20_000))
                .andExpect(jsonPath("$.data.shops[?(@.shop.id == %d)].coin_discount".formatted(c.shopA())).value(700))
                .andExpect(jsonPath("$.data.warnings.length()").value(0));
    }

    /** Giỏ trộn: freeship sàn chỉ cho shop A → phí ship shop B giữ nguyên, tiền hàng shop B không tính vào đơn tối thiểu. */
    @Test
    void freeshipVoucherLimitedToOneShop() throws Exception {
        Cart c = cart();
        long shipV = freeship(50_000L);
        jdbc.update("INSERT INTO voucher_vendors (voucher_id, vendor_id, created_at) VALUES (?, ?, now())", shipV, c.vendorA());
        previewBody(c.user(), body(c, vouchers(null, shipV, null, null), false, "")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summary.freeship_discount").value(15_000))
                .andExpect(jsonPath("$.data.shops[?(@.shop.id == %d)].freeship_discount".formatted(c.shopB())).value(0));
        jdbc.update("UPDATE voucher_vendors SET vendor_id = ? WHERE voucher_id = ?", data.shop(), shipV);
        previewBody(c.user(), body(c, vouchers(null, shipV, null, null), false, ""))
                .andExpect(jsonPath("$.data.warnings[0].reason").value("SHOP_NOT_IN_SCOPE"))
                .andExpect(jsonPath("$.data.summary.freeship_discount").value(0));
    }

    /** Cây ngành 3 cấp thật: checkout và nhãn Freeship ở tìm kiếm (hai câu SQL khác nhau) phải cho cùng kết quả (policy 4.2). */
    @Test
    void childCategoryVoucherNeverCoversTheParentInCheckoutAndSearch() throws Exception {
        long root = data.base().category("Điện tử", null);
        long phone = data.base().category("Điện thoại", root);
        long android = data.base().category("Android", phone);
        long laptop = data.base().category("Laptop", root);
        long[] at = {root, phone, android, laptop};
        // Nhãn Freeship xét mọi mã sàn đang mở: tạm tắt mã "toàn sàn" các test khác để lại trong CSDL dùng chung
        List<Long> others = jdbc.queryForList("SELECT id FROM vouchers WHERE is_active AND type = 'FREESHIP' "
                + "AND vendor_id IS NULL", Long.class);
        others.forEach(id -> jdbc.update("UPDATE vouchers SET is_active = FALSE WHERE id = ?", id));
        try {
            assertScope(at, List.of(root), List.of(), true, true, true, true);
            assertScope(at, List.of(phone), List.of(), false, true, true, false);
            assertScope(at, List.of(android), List.of(), false, false, true, false);
            assertScope(at, List.of(root), List.of(phone), true, false, false, true);
            assertScope(at, List.of(phone), List.of(android), false, true, false, false);
        } finally {
            others.forEach(id -> jdbc.update("UPDATE vouchers SET is_active = TRUE WHERE id = ?", id));
        }
    }

    private void assertScope(long[] at, List<Long> chosen, List<Long> excluded, boolean... applies) throws Exception {
        long v = freeship(50_000L);
        jdbc.update("UPDATE vouchers SET scope = 'CATEGORY' WHERE id = ?", v);
        chosen.forEach(c -> jdbc.update("INSERT INTO voucher_categories (voucher_id, category_id, created_at) "
                + "VALUES (?, ?, now())", v, c));
        excluded.forEach(c -> jdbc.update("INSERT INTO voucher_excluded_categories (voucher_id, category_id, created_at) "
                + "VALUES (?, ?, now())", v, c));
        for (int i = 0; i < at.length; i++) {
            long u = customer();
            long addr = data.address(u, 79, "26740", true);
            long shop = data.shop();
            data.pickup(shop, 79, "26740");
            Sku sku = data.sku(shop, 200_000, 20);
            jdbc.update("UPDATE products SET category_id = ? WHERE id = ?", at[i], sku.productId());
            boolean expected = applies[i];
            String what = "chọn " + chosen + " loại " + excluded + " món ở ngành " + at[i];
            previewBody(u, "{\"cart_item_ids\":" + ids(addLine(u, sku.variantId(), 1)) + ",\"address_id\":" + addr
                    + ",\"vouchers\":" + vouchers(null, v, null, null) + "}").andExpect(status().isOk())
                    .andExpect(r -> assertThat(com.jayway.jsonpath.JsonPath.<Integer>read(
                            r.getResponse().getContentAsString(), "$.data.summary.freeship_discount") > 0)
                            .as("checkout: " + what).isEqualTo(expected));
            Boolean badge = named.queryForObject("SELECT " + ProductSearchSqlBuilder.PLATFORM_FREESHIP_EXISTS
                    + " FROM products p WHERE p.id = :id", Map.of("id", sku.productId(), "now",
                    java.sql.Timestamp.from(clock.instant())), Boolean.class);
            assertThat(badge).as("tìm kiếm: " + what).isEqualTo(expected);
        }
        jdbc.update("UPDATE vouchers SET is_active = FALSE WHERE id = ?", v);
    }

    @Test
    void autoModePicksTheBestShopVoucher() throws Exception {
        Cart c = cart();
        shopFixed(c.vendorA(), 20_000);
        long better = shopFixed(c.vendorA(), 60_000);
        previewBody(c.user(), "{\"cart_item_ids\":" + ids(c.lineA(), c.lineB()) + "}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.shops[?(@.shop.id == %d)].shop_voucher.id".formatted(c.shopA())).value(
                        (int) better))
                .andExpect(jsonPath("$.data.best_selection.is_current_best").value(true));
    }

    @Test
    void manualSelectionReportsDroppedVoucherAndBetterCombo() throws Exception {
        Cart c = cart();
        long tooHigh = voucher("SHOP", c.vendorA(), "FIXED_AMOUNT", 50_000, null, 1_000_000, 100, 1, "VENDOR");
        long good = shopFixed(c.vendorA(), 40_000);
        previewBody(c.user(), body(c, vouchers(null, null, c.shopA(), tooHigh), false, ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.warnings[0].voucher_id").value((int) tooHigh))
                .andExpect(jsonPath("$.data.warnings[0].reason").value("MIN_ORDER_NOT_MET"))
                .andExpect(jsonPath("$.data.summary.shop_discount").value(0))
                .andExpect(jsonPath("$.data.best_selection.is_current_best").value(false));
        assertThat(good).isPositive();
    }

    /** Mã freeship của shop phát hành trước V38 vẫn nằm trong Kho nhưng không còn giảm được gì (policy 5.2). */
    @Test
    void legacyShopFreeshipVoucherIsReportedAsDisabled() throws Exception {
        Cart c = cart();
        long legacy = voucher("SHOP", c.vendorA(), "FREESHIP", 25_000, 25_000L, 0, 100, 1, "VENDOR");
        previewBody(c.user(), body(c, vouchers(null, null, c.shopA(), legacy), false, ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.warnings[0].voucher_id").value((int) legacy))
                .andExpect(jsonPath("$.data.warnings[0].reason").value("DISABLED"))
                .andExpect(jsonPath("$.data.summary.shop_discount").value(0));
    }

    @Test
    void placingConsumesVouchersWritesAllocationsAndSpendsCoins() throws Exception {
        Cart c = cart();
        long shopV = shopFixed(c.vendorA(), 50_000);
        long platV = platformFixed(30_000, 100);
        long shipV = freeship(30_000L);
        coins(c.user(), 1_000);

        long session = Long.parseLong(json(placeBody(c.user(),
                body(c, vouchers(platV, shipV, c.shopA(), shopV), true, ",\"payment_method\":\"COD\""))
                .andExpect(status().isCreated()).andReturn(), "$.data.id"));

        assertThat(usedCount(shopV)).isEqualTo(1);
        assertThat(usedCount(platV)).isEqualTo(1);
        assertThat(usedCount(shipV)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM voucher_usages WHERE checkout_session_id = ?", Long.class,
                session)).isEqualTo(3);
        Long shopUsageOrder = jdbc.queryForObject("SELECT order_id FROM voucher_usages WHERE checkout_session_id = ? "
                + "AND voucher_id = ?", Long.class, session, shopV);
        Long orderA = jdbc.queryForObject("SELECT id FROM orders WHERE checkout_session_id = ? AND vendor_id = ?",
                Long.class, session, c.vendorA());
        assertThat(shopUsageOrder).isEqualTo(orderA);

        Map<String, Object> a = jdbc.queryForMap("SELECT discount_amount, platform_discount_amount, shipping_discount_amount, "
                + "coin_used_count, grand_total FROM orders WHERE id = ?", orderA);
        assertThat(((Number) a.get("discount_amount")).longValue()).isEqualTo(50_000);
        assertThat(((Number) a.get("platform_discount_amount")).longValue()).isEqualTo(21_000);
        assertThat(((Number) a.get("shipping_discount_amount")).longValue()).isEqualTo(10_000);
        assertThat(((Number) a.get("coin_used_count")).intValue()).isEqualTo(700);
        assertThat(((Number) a.get("grand_total")).longValue()).isEqualTo(400_000 + 15_000 - 50_000 - 21_000 - 10_000 - 700);
        mvc.perform(get("/api/v1/me/orders/" + orderA).header("Authorization", auth(c.user()))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.money.shop_discount").value(50_000))
                .andExpect(jsonPath("$.data.money.platform_discount").value(21_000))
                .andExpect(jsonPath("$.data.money.freeship_discount").value(10_000))
                .andExpect(jsonPath("$.data.money.coin_discount").value(700))
                .andExpect(jsonPath("$.data.money.discount_total").value(81_700));
        assertThat(jdbc.queryForObject("SELECT sum(shop_discount) FROM order_items WHERE order_id = ?", Long.class, orderA))
                .isEqualTo(50_000);
        assertThat(jdbc.queryForObject("SELECT sum(gross_amount) FROM order_items WHERE order_id = ?", Long.class, orderA))
                .isEqualTo(350_000);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM order_discounts od JOIN orders o ON o.id = od.order_id "
                + "WHERE o.checkout_session_id = ? AND od.voucher_id IS NOT NULL", Long.class, session)).isEqualTo(5);
        assertThat(coinBalance(c.user())).isZero();
        assertThat(jdbc.queryForObject("SELECT amount FROM coin_transactions WHERE user_id = ? AND type = 'USED_AT_CHECKOUT'",
                Integer.class, c.user())).isEqualTo(-1_000);
    }

    @Test
    void voucherExhaustedBetweenPreviewAndPlaceIs4221() throws Exception {
        Cart c = cart();
        long platV = platformFixed(30_000, 1);
        previewBody(c.user(), body(c, vouchers(platV, null, null, null), false, ""))
                .andExpect(jsonPath("$.data.vouchers_applied.platform.id").value((int) platV));
        jdbc.update("UPDATE vouchers SET used_count = 1 WHERE id = ?", platV);   // người khác vừa dùng lượt cuối
        placeBody(c.user(), body(c, vouchers(platV, null, null, null), false, ",\"payment_method\":\"COD\""))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("GNE-VCH-4221"))
                .andExpect(jsonPath("$.details.voucher_id").value((int) platV))
                .andExpect(jsonPath("$.details.reason").value("OUT_OF_QUOTA"));
        assertThat(data.cartLines(c.user())).isEqualTo(2);   // rollback cả phiên
    }

    @Test
    void cancellingOrdersRestoresShopVoucherFirstAndPlatformWhenAllCancelled() throws Exception {
        Cart c = cart();
        long shopV = shopFixed(c.vendorA(), 50_000);
        long platV = platformFixed(30_000, 100);
        coins(c.user(), 1_000);
        long session = Long.parseLong(json(placeBody(c.user(),
                body(c, vouchers(platV, null, c.shopA(), shopV), true, ",\"payment_method\":\"COD\""))
                .andExpect(status().isCreated()).andReturn(), "$.data.id"));
        long orderA = jdbc.queryForObject("SELECT id FROM orders WHERE checkout_session_id = ? AND vendor_id = ?",
                Long.class, session, c.vendorA());
        long orderB = jdbc.queryForObject("SELECT id FROM orders WHERE checkout_session_id = ? AND vendor_id = ?",
                Long.class, session, c.vendorB());
        int coinA = jdbc.queryForObject("SELECT coin_used_count FROM orders WHERE id = ?", Integer.class, orderA);

        cancelOrder(c.user(), orderA).andExpect(status().isOk());
        assertThat(usedCount(shopV)).isZero();
        assertThat(usedCount(platV)).isEqualTo(1);              // còn đơn B → voucher sàn chưa hoàn
        assertThat(coinBalance(c.user())).isEqualTo(coinA);

        cancelOrder(c.user(), orderB).andExpect(status().isOk());
        assertThat(usedCount(platV)).isZero();
        assertThat(coinBalance(c.user())).isEqualTo(1_000);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM voucher_usages WHERE checkout_session_id = ?", Long.class,
                session)).isZero();
        // hoàn giữ hạn lô gốc
        assertThat(jdbc.queryForObject("SELECT count(*) FROM coin_transactions WHERE user_id = ? AND type = 'ORDER_REFUND' "
                + "AND expires_at IS NOT NULL", Long.class, c.user())).isGreaterThanOrEqualTo(2);
    }

    @Test
    void expiredSessionRestoresEverything() throws Exception {
        Cart c = cart();
        long shopV = shopFixed(c.vendorA(), 50_000);
        long platV = platformFixed(30_000, 100);
        coins(c.user(), 600);
        placeBody(c.user(), body(c, vouchers(platV, null, c.shopA(), shopV), true,
                ",\"payment_method\":\"VNPAY\",\"return_url\":\"http://localhost:4321/checkout/result\""))
                .andExpect(status().isCreated());
        assertThat(coinBalance(c.user())).isZero();
        clock.advance(Duration.ofMinutes(16));
        sweeper.run();
        assertThat(usedCount(shopV)).isZero();
        assertThat(usedCount(platV)).isZero();
        assertThat(coinBalance(c.user())).isEqualTo(600);
        sweeper.run();   // chạy lại không hoàn hai lần
        assertThat(coinBalance(c.user())).isEqualTo(600);
    }

    @Test
    void lastVoucherUseIsGrantedToExactlyOneConcurrentBuyer() throws Exception {
        long platV = platformFixed(30_000, 1);
        int buyers = 6;
        List<Cart> carts = new ArrayList<>();
        for (int i = 0; i < buyers; i++) {
            carts.add(cart());
        }
        ExecutorService pool = Executors.newFixedThreadPool(buyers);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (Cart c : carts) {
            Callable<Integer> job = () -> {
                go.await();
                return placeBody(c.user(), body(c, vouchers(platV, null, null, null), false,
                        ",\"payment_method\":\"COD\"")).andReturn().getResponse().getStatus();
            };
            results.add(pool.submit(job));
        }
        go.countDown();
        int ok = 0;
        int rejected = 0;
        for (Future<Integer> f : results) {
            int st = f.get();
            if (st == 201) ok++;
            else if (st == 422) rejected++;
        }
        pool.shutdown();
        assertThat(ok).isEqualTo(1);
        assertThat(rejected).isEqualTo(buyers - 1);
        assertThat(usedCount(platV)).isEqualTo(1);
    }

    @Test
    void pickerListsShopVouchersWithReasons() throws Exception {
        Cart c = cart();
        long ok = shopFixed(c.vendorA(), 20_000);
        long far = voucher("SHOP", c.vendorA(), "FIXED_AMOUNT", 90_000, null, 900_000, 100, 1, "VENDOR");
        picker(c.user(), "{\"cart_item_ids\":" + ids(c.lineA(), c.lineB()) + ",\"scope\":\"SHOP\",\"shop_id\":"
                + c.shopA() + "}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.voucher.id == %d)].is_eligible".formatted(ok)).value(true))
                .andExpect(jsonPath("$.data[?(@.voucher.id == %d)].estimated_discount".formatted(ok)).value(20_000))
                .andExpect(jsonPath("$.data[?(@.voucher.id == %d)].ineligible_reason".formatted(far))
                        .value("MIN_ORDER_NOT_MET"));
        String code = jdbc.queryForObject("SELECT code FROM vouchers WHERE id = ?", String.class, ok);
        picker(c.user(), "{\"cart_item_ids\":" + ids(c.lineA()) + ",\"code\":\"" + code.toLowerCase() + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));
        picker(c.user(), "{\"cart_item_ids\":" + ids(c.lineA()) + ",\"code\":\"KHONGCOMA\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("GNE-VCH-4041"));
    }
}
