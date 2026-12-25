package com.genie.promotion.flashsale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.common.domain.UserRole;
import com.genie.order.reservation.application.ExpiredSessionSweeper;
import com.genie.promotion.flashsale.application.FlashSaleClockJob;
import com.genie.promotion.stacking.PromotionCheckoutTestSupport;
import com.genie.support.OrderTestData.Sku;
import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Flash Sale (plan C6 X06.05, X07.03 — UC-PRO-05, UC-PRO-06): tạo → shop đăng ký → duyệt → lên lịch → cron mở → mua giá
 * Flash 1 đơn vị → hết hạn trả suất; nhiều người mua song song không vượt suất (kịch bản tiền TS 14).
 */
class FlashSaleIT extends PromotionCheckoutTestSupport {

    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    @Autowired
    private FlashSaleClockJob job;

    @Autowired
    private ExpiredSessionSweeper sweeper;

    private long staff() {
        long id = customer();
        jdbc.update("UPDATE users SET role = 'STAFF' WHERE id = ?", id);
        jdbc.update("INSERT INTO admin_profiles (user_id, full_name, is_active_moderator, staff_title, created_at, updated_at) "
                + "VALUES (?, 'Nhân viên test', FALSE, NULL, now(), now())", id);
        Long admin = jdbc.queryForObject("SELECT id FROM users WHERE email = 'yen.dh@genie.example'", Long.class);
        jdbc.update("INSERT INTO staff_permissions (staff_user_id, permission, granted_by_admin_id, granted_at) "
                + "VALUES (?, 'MANAGE_VOUCHER', ?, now())", id, admin);
        return id;
    }

    private String as(long user, UserRole role) {
        return "Bearer " + jwtService.issue(user, role, 1L).token();
    }

    private ResultActions call(MockHttpServletRequestBuilder req, String auth, String body) throws Exception {
        req.header(HttpHeaders.AUTHORIZATION, auth);
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(req);
    }

    /** Khung giờ riêng mỗi test (ngày ngẫu nhiên trong tương lai) để không chồng giờ với chiến dịch của test khác. */
    private Instant uniqueStart() {
        return clock.instant().plus(Duration.ofDays(ThreadLocalRandom.current().nextLong(30, 20_000)))
                .truncatedTo(ChronoUnit.HOURS);
    }

    private String campaignBody(String name, Instant start, Instant end, LocalDate deadline) {
        return "{\"name\":\"" + name + "\",\"starts_at\":\"" + start + "\",\"ends_at\":\"" + end
                + "\",\"max_items_per_shop\":2,\"registration_deadline\":\"" + deadline + "\"}";
    }

    private long createCampaign(String admin, Instant start) throws Exception {
        return Long.parseLong(json(call(post("/api/v1/admin/flash-sales"), admin,
                campaignBody("Flash test", start, start.plus(Duration.ofHours(2)), clock.instant().atZone(VN).toLocalDate()))
                .andExpect(status().isCreated()).andReturn(), "$.data.id"));
    }

    private ResultActions register(long vendor, long campaign, long variant, long price, int stock) throws Exception {
        return call(post("/api/v1/seller/flash-sales/" + campaign + "/items"), as(vendor, UserRole.VENDOR),
                "{\"variant_id\":" + variant + ",\"flash_price\":" + price + ",\"flash_stock\":" + stock + "}");
    }

    /** Chiến dịch đã mở bán: SKU giá 100k tồn {@code stock}, Flash 80k × {@code slots} suất. Trả {campaign, item, sku}. */
    private record Live(long campaign, long item, Sku sku) {
    }

    private Live live(int stock, int slots) throws Exception {
        String admin = as(staff(), UserRole.STAFF);
        Instant start = uniqueStart();
        long campaign = createCampaign(admin, start);
        long vendor = data.shop();
        data.pickup(vendor, 79, "26740");
        Sku sku = data.sku(vendor, 100_000, stock);
        long item = Long.parseLong(json(register(vendor, campaign, sku.variantId(), 80_000, slots)
                .andExpect(status().isCreated()).andReturn(), "$.data.id"));
        call(patch("/api/v1/admin/flash-sales/" + campaign + "/items/" + item), admin, "{\"status\":\"APPROVED\"}")
                .andExpect(status().isOk());
        call(post("/api/v1/admin/flash-sales/" + campaign + "/schedule"), admin, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SCHEDULED"));
        clock.set(start.plus(Duration.ofMinutes(1)));
        job.tick();
        assertThat(jdbc.queryForObject("SELECT status FROM flash_sale_campaigns WHERE id = ?", String.class, campaign))
                .isEqualTo("ACTIVE");
        return new Live(campaign, item, sku);
    }

    private int[] counts(long item) {
        return jdbc.queryForObject("SELECT reserved_count, sold_count, flash_stock FROM flash_sale_items WHERE id = ?",
                (rs, n) -> new int[] {rs.getInt(1), rs.getInt(2), rs.getInt(3)}, item);
    }

    @Test
    void adminRulesAndSellerRegistrationValidation() throws Exception {
        String admin = as(staff(), UserRole.STAFF);
        Instant start = uniqueStart();
        long campaign = createCampaign(admin, start);
        call(post("/api/v1/admin/flash-sales"), admin, campaignBody("Trùng giờ", start.plus(Duration.ofMinutes(30)),
                start.plus(Duration.ofHours(1)), clock.instant().atZone(VN).toLocalDate()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("GNE-PRO-4094"));
        call(post("/api/v1/admin/flash-sales"), admin, campaignBody("Quá dài", start.plus(Duration.ofDays(3)),
                start.plus(Duration.ofDays(3)).plus(Duration.ofHours(25)), clock.instant().atZone(VN).toLocalDate()))
                .andExpect(status().isUnprocessableEntity());
        call(post("/api/v1/admin/flash-sales/" + campaign + "/schedule"), admin, null)
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("GNE-PRO-4224"));

        long vendor = data.shop();
        Sku sku = data.sku(vendor, 100_000, 10);
        register(vendor, campaign, sku.variantId(), 90_000, 5).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("GNE-PRO-4221"));
        register(vendor, campaign, sku.variantId(), 80_000, 50).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("GNE-PRO-4221"));
        register(vendor, campaign, sku.variantId(), 85_000, 5).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"));
        Sku s2 = data.sku(vendor, 100_000, 10);
        Sku s3 = data.sku(vendor, 100_000, 10);
        register(vendor, campaign, s2.variantId(), 80_000, 5).andExpect(status().isCreated());
        register(vendor, campaign, s3.variantId(), 80_000, 5).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("GNE-PRO-4223"));   // max_items_per_shop = 2

        call(get("/api/v1/seller/flash-sales"), as(vendor, UserRole.VENDOR), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == %d)].registered_count".formatted(campaign)).value(2));

        clock.set(clock.instant().plus(Duration.ofDays(1)));   // qua hạn đăng ký (hôm nay)
        register(vendor, campaign, s2.variantId(), 80_000, 4).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("GNE-PRO-4223"));
    }

    @Test
    void firstUnitIsSoldAtFlashPriceOncePerBuyer() throws Exception {
        Live l = live(10, 5);
        long u = customer();
        long addr = data.address(u, 79, "26740", true);
        long line = addLine(u, l.sku().variantId(), 2);
        String body = "{\"cart_item_ids\":[" + line + "],\"address_id\":" + addr + ",\"vouchers\":{}";
        previewBody(u, body + "}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.shops[0].items[0].flash_sale.flash_price").value(80_000))
                .andExpect(jsonPath("$.data.shops[0].items[0].line_total").value(180_000))
                .andExpect(jsonPath("$.data.summary.subtotal").value(180_000));
        placeBody(u, body + ",\"payment_method\":\"COD\"}").andExpect(status().isCreated());
        assertThat(counts(l.item())).containsExactly(0, 1, 5);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM order_items oi JOIN orders o ON o.id = oi.order_id "
                + "WHERE o.customer_id = ? AND oi.unit_price = 80000 AND oi.quantity = 1", Long.class, u)).isEqualTo(1);

        long again = addLine(u, l.sku().variantId(), 1);
        previewBody(u, "{\"cart_item_ids\":[" + again + "],\"address_id\":" + addr + ",\"vouchers\":{}}")
                .andExpect(jsonPath("$.data.shops[0].items[0].flash_sale").doesNotExist())
                .andExpect(jsonPath("$.data.summary.subtotal").value(100_000));

        call(get("/api/v1/public/products/" + l.sku().productId()), as(u, UserRole.CUSTOMER), null)
                .andExpect(jsonPath("$.data.flash_sale.flash_price").value(80_000))
                .andExpect(jsonPath("$.data.flash_sale.sold_count").value(1));
    }

    @Test
    void unpaidOnlineOrderReleasesSlotWhenExpired() throws Exception {
        Live l = live(10, 2);
        long u = customer();
        long addr = data.address(u, 79, "26740", true);
        long line = addLine(u, l.sku().variantId(), 1);
        placeBody(u, "{\"cart_item_ids\":[" + line + "],\"address_id\":" + addr
                + ",\"vouchers\":{},\"payment_method\":\"VNPAY\",\"return_url\":\"http://localhost:4321/checkout/result\"}")
                .andExpect(status().isCreated());
        assertThat(counts(l.item())).containsExactly(1, 0, 2);
        clock.advance(Duration.ofMinutes(16));
        sweeper.run();
        assertThat(counts(l.item())).containsExactly(0, 0, 2);
        assertThat(jdbc.queryForObject("SELECT status FROM flash_sale_purchases WHERE user_id = ?", String.class, u))
                .isEqualTo("RELEASED");
    }

    /** Plan 2026-12-24 SL01.08 — khối trang chủ không hiện hàng đã ẩn / của shop bị đình chỉ, và vẫn đủ số thẻ. */
    @Test
    void publicBlockSkipsHiddenProductsAndSuspendedShops() throws Exception {
        String admin = as(staff(), UserRole.STAFF);
        Instant start = uniqueStart();
        long campaign = createCampaign(admin, start);
        Sku[] skus = new Sku[3];
        for (int i = 0; i < 3; i++) {
            long vendor = data.shop();
            skus[i] = data.sku(vendor, 100_000, 10);
            long item = Long.parseLong(json(register(vendor, campaign, skus[i].variantId(), 80_000, 5)
                    .andExpect(status().isCreated()).andReturn(), "$.data.id"));
            call(patch("/api/v1/admin/flash-sales/" + campaign + "/items/" + item), admin, "{\"status\":\"APPROVED\"}")
                    .andExpect(status().isOk());
        }
        call(post("/api/v1/admin/flash-sales/" + campaign + "/schedule"), admin, null).andExpect(status().isOk());
        clock.set(start.plus(Duration.ofMinutes(1)));
        job.tick();
        data.setProductStatus(skus[0].productId(), "HIDDEN");
        jdbc.update("UPDATE users SET status = 'SUSPENDED' WHERE id = ?", skus[1].vendorUserId());

        mvc.perform(get("/api/v1/public/flash-sales/current").param("limit", "1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(campaign))
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(skus[2].productId()));
    }

    /**
     * Mọi nơi quyết định "mua được" phải cho cùng kết quả với cùng trạng thái shop (plan 2026-12-24 SL06.03): tìm kiếm, trang
     * sản phẩm, trang shop, giỏ, yêu thích, Flash Sale. Thêm nơi mới hoặc trạng thái mới thì thêm vào đây.
     */
    @Test
    void everyEntryPointAgreesOnWhichShopsCanSell() throws Exception {
        List<String> breakShop = List.of(
                "UPDATE users SET status = 'ACTIVE' WHERE id = ?",
                "UPDATE users SET status = 'SUSPENDED' WHERE id = ?",
                "UPDATE users SET status = 'LOCKED' WHERE id = ?",
                "UPDATE vendor_profiles SET kyc_status = 'PENDING' WHERE user_id = ?",
                "UPDATE vendor_profiles SET kyc_status = 'SUPPLEMENT_REQUESTED' WHERE user_id = ?",
                "UPDATE vendor_profiles SET kyc_status = 'REJECTED' WHERE user_id = ?");
        String admin = as(staff(), UserRole.STAFF);
        Instant start = uniqueStart();
        long campaign = createCampaign(admin, start);
        List<Sku> skus = new ArrayList<>();
        for (int i = 0; i < breakShop.size(); i++) {
            Sku s = data.sku(data.shop(), 100_000, 10);
            skus.add(s);
            long item = Long.parseLong(json(register(s.vendorUserId(), campaign, s.variantId(), 80_000, 5)
                    .andExpect(status().isCreated()).andReturn(), "$.data.id"));
            call(patch("/api/v1/admin/flash-sales/" + campaign + "/items/" + item), admin, "{\"status\":\"APPROVED\"}")
                    .andExpect(status().isOk());
        }
        call(post("/api/v1/admin/flash-sales/" + campaign + "/schedule"), admin, null).andExpect(status().isOk());
        clock.set(start.plus(Duration.ofMinutes(1)));
        job.tick();
        long u = buyer();
        for (Sku s : skus) {
            addLine(u, s.variantId(), 1);
            call(put("/api/v1/me/wishlist/" + s.productId()), auth(u), null).andExpect(status().isNoContent());
        }
        for (int i = 0; i < skus.size(); i++) {
            // Có người mở trang trước khi shop bị khóa: bản nhớ đệm không được giữ trang tiếp tục mở
            mvc.perform(get("/api/v1/public/products/" + skus.get(i).productId())).andExpect(status().isOk());
            mvc.perform(get("/api/v1/public/shops/" + jdbc.queryForObject("SELECT id FROM vendor_profiles WHERE user_id = ?",
                    Long.class, skus.get(i).vendorUserId()))).andExpect(status().isOk());
            jdbc.update(breakShop.get(i), skus.get(i).vendorUserId());
        }

        String cart = call(get("/api/v1/me/cart"), auth(u), null).andReturn().getResponse().getContentAsString();
        String wishlist = call(get("/api/v1/me/wishlist"), auth(u), null).andReturn().getResponse().getContentAsString();
        String flash = mvc.perform(get("/api/v1/public/flash-sales/current").param("limit", "20")).andReturn().getResponse()
                .getContentAsString();
        for (int i = 0; i < skus.size(); i++) {
            Sku s = skus.get(i);
            String name = jdbc.queryForObject("SELECT name FROM products WHERE id = ?", String.class, s.productId());
            Long shopId = jdbc.queryForObject("SELECT id FROM vendor_profiles WHERE user_id = ?", Long.class, s.vendorUserId());
            Map<String, Boolean> sells = new LinkedHashMap<>();
            sells.put("tìm kiếm", !ids(mvc.perform(get("/api/v1/public/products").param("q", name)).andReturn().getResponse()
                    .getContentAsString(), "$.data[?(@.id == " + s.productId() + ")].id").isEmpty());
            sells.put("trang sản phẩm", mvc.perform(get("/api/v1/public/products/" + s.productId())).andReturn()
                    .getResponse().getStatus() == 200);
            sells.put("trang shop", mvc.perform(get("/api/v1/public/shops/" + shopId)).andReturn().getResponse()
                    .getStatus() == 200);
            sells.put("giỏ hàng", ids(cart, "$.data.shops[*].items[?(@.variant_id == " + s.variantId() + ")].is_available")
                    .contains(true));
            sells.put("yêu thích", !ids(wishlist, "$.data[?(@.is_purchasable == true && @.product_id == " + s.productId() + ")].product_id")
                    .isEmpty());
            sells.put("Flash Sale", !ids(flash, "$.data.items[?(@.id == " + s.productId() + ")].id").isEmpty());
            boolean expected = i == 0;
            assertThat(sells).as(breakShop.get(i)).allSatisfy((where, ok) -> assertThat(ok).as(where).isEqualTo(expected));
        }
    }

    private static List<Object> ids(String body, String path) {
        return JsonPath.read(body, path);
    }

    @Test
    void concurrentBuyersNeverExceedFlashSlots() throws Exception {
        Live l = live(50, 3);
        int buyers = 8;
        long[] users = new long[buyers];
        long[] addrs = new long[buyers];
        long[] lines = new long[buyers];
        for (int i = 0; i < buyers; i++) {
            users[i] = customer();
            addrs[i] = data.address(users[i], 79, "26740", true);
            lines[i] = addLine(users[i], l.sku().variantId(), 1);
        }
        ExecutorService pool = Executors.newFixedThreadPool(buyers);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < buyers; i++) {
            final int k = i;
            Callable<Integer> c = () -> {
                go.await();
                return placeBody(users[k], "{\"cart_item_ids\":[" + lines[k] + "],\"address_id\":" + addrs[k]
                        + ",\"vouchers\":{},\"payment_method\":\"COD\"}").andReturn().getResponse().getStatus();
            };
            results.add(pool.submit(c));
        }
        go.countDown();
        for (Future<Integer> f : results) {
            assertThat(f.get()).isIn(201, 409);
        }
        pool.shutdown();
        int[] c = counts(l.item());
        assertThat(c[0] + c[1]).isEqualTo(3);
        assertThat(c[1]).isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM flash_sale_purchases WHERE flash_sale_item_id = ? "
                + "AND status <> 'RELEASED'", Long.class, l.item())).isEqualTo(3);
    }
}
