package com.genie.policy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.order.order.application.AutoCompleteOrdersJob;
import com.genie.payment.escrow.application.EscrowFacade;
import com.genie.payment.ledger.application.LedgerReconciliationJob;
import com.genie.promotion.coin.application.CoinBalanceHasher;
import com.genie.shipping.shipment.application.CarrierWebhookService;
import com.genie.shipping.shipment.domain.CarrierType;
import com.genie.support.OrderTestData;
import com.genie.support.refund.RefundTestSupport;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Nghiệm thu policy voucher / commission / escrow / refund: chạy đủ bài D1 → K10 (mục 13) qua API thật, từ đặt hàng tới giải
 * ngân hoặc hoàn tiền, so khách – shop – sàn với lời giải mục 16 (plan 2026-12-22 P10.01).
 */
class PolicyScenariosIT extends RefundTestSupport {

    private static final int SAME_PROVINCE = 79;
    private static final int OTHER_PROVINCE = 1;
    private static final String BANK_JSON =
            "{\"bank_code\":\"VCB\",\"account_number\":\"0071000006712\",\"account_holder\":\"tran thi mai\"}";

    @Autowired EscrowFacade escrows;
    @Autowired LedgerReconciliationJob reconciliation;
    @Autowired AutoCompleteOrdersJob autoComplete;
    @Autowired CoinBalanceHasher hasher;
    @Autowired StringRedisTemplate redis;
    @Autowired CarrierWebhookService carrier;

    private final List<Long> platformVouchers = new ArrayList<>();
    private List<Long> hiddenVouchers = List.of();
    private long user;
    private long address;

    @BeforeEach
    void newBuyer() {
        user = buyer();
        address = data.address(user, SAME_PROVINCE, "26740", true);
    }

    /** CSDL test dùng chung: tạm tắt voucher sàn test khác để lại, nếu không bước tự chọn mã tốt nhất sẽ nhặt phải. */
    @BeforeEach
    void hideForeignPlatformVouchers() {
        hiddenVouchers = jdbc.queryForList(
                "UPDATE vouchers SET is_active = FALSE WHERE vendor_id IS NULL AND is_active RETURNING id", Long.class);
    }

    /** Tắt voucher sàn của test này để không rơi vào test khác, rồi bật lại voucher đã tạm tắt. */
    @AfterEach
    void restorePlatformVouchers() {
        platformVouchers.forEach(id -> jdbc.update("UPDATE vouchers SET is_active = FALSE WHERE id = ?", id));
        hiddenVouchers.forEach(id -> jdbc.update("UPDATE vouchers SET is_active = TRUE WHERE id = ?", id));
    }

    // ===== dựng dữ liệu =====

    /** Ship 15.000đ cùng tỉnh, 30.000đ khác tỉnh (bảng phí giả lập — policy 5.1). */
    private long shop(int province) {
        long id = data.shop();
        data.pickup(id, province, SAME_PROVINCE == province ? "26740" : "00001");
        return id;
    }

    private long category(Long parent, String rate) {
        long id = data.base().category();
        jdbc.update("UPDATE categories SET parent_id = ?, commission_rate = CAST(? AS numeric) WHERE id = ?", parent, rate, id);
        Set<String> cached = redis.keys("cache:*");
        if (cached != null && !cached.isEmpty()) {
            redis.delete(cached);
        }
        return id;
    }

    private long line(long shop, Long category, long price, int qty) throws Exception {
        OrderTestData.Sku sku = data.sku(shop, price, 50);
        if (category != null) {
            jdbc.update("UPDATE products SET category_id = ? WHERE id = ?", category, sku.productId());
        }
        return addLine(user, sku.variantId(), qty);
    }

    private long voucher(String type, Long vendor, String kind, long value, Long cap, long min, Long category, Long excluded) {
        long id = data.base().voucher(null, now()).type(type).create();
        jdbc.update("UPDATE vouchers SET vendor_id = ?, discount_type = ?, discount_value = ?, max_discount_cap = ?, "
                + "min_order_value = ?, scope = ?, sponsor_type = ?, usage_per_user = 5 WHERE id = ?", vendor, kind, value, cap, min,
                category == null ? "ALL" : "CATEGORY", vendor == null ? "PLATFORM" : "VENDOR", id);
        if (category != null) {
            jdbc.update("INSERT INTO voucher_categories (voucher_id, category_id, created_at) VALUES (?, ?, now())", id,
                    category);
        }
        if (excluded != null) {
            jdbc.update("INSERT INTO voucher_excluded_categories (voucher_id, category_id, created_at) VALUES (?, ?, now())",
                    id, excluded);
        }
        if (vendor == null) {
            platformVouchers.add(id);
        }
        return id;
    }

    private void coins(int amount) {
        jdbc.update("INSERT INTO coin_transactions (user_id, amount, type, label, expires_at, created_at) "
                + "VALUES (?, ?, 'CHECK_IN', 'test', ?, now())", user, amount,
                Timestamp.from(clock.instant().plus(Duration.ofDays(365))));
        jdbc.update("INSERT INTO user_coins (user_id, balance, version, balance_hash, last_updated) VALUES (?, ?, 0, ?, now())",
                user, amount, hasher.hash(user, amount));
    }

    private int coinBalance() {
        return jdbc.queryForObject("SELECT balance FROM user_coins WHERE user_id = ?", Integer.class, user);
    }

    // ===== đặt hàng =====

    /** {@code shopVouchers} = từng cặp {vendor, voucher}. */
    private String selection(Long platform, Long freeship, long[]... shopVouchers) {
        return "{\"platform_voucher_id\":" + platform + ",\"freeship_voucher_id\":" + freeship + ",\"shop_vouchers\":["
                + Arrays.stream(shopVouchers).map(v -> "{\"shop_id\":" + data.base().shopIdOf(v[0]) + ",\"voucher_id\":" + v[1]
                + "}").collect(Collectors.joining(",")) + "]}";
    }

    private String body(String vouchers, String extra, long... lines) {
        return "{\"cart_item_ids\":" + Arrays.toString(lines) + ",\"address_id\":" + address
                + (vouchers == null ? "" : ",\"vouchers\":" + vouchers) + extra + "}";
    }

    private ResultActions call(String path, String json) throws Exception {
        return mvc.perform(post("/api/v1/me/" + path).header(HttpHeaders.AUTHORIZATION, auth(user))
                .header("Idempotency-Key", OrderTestData.key()).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /** Đặt và trả tiền; trả {@code vendor → đơn con}. */
    private Map<Long, One> buy(String method, long expectedTotal, String vouchers, String extra, long... lines)
            throws Exception {
        var r = call("checkout-sessions", body(vouchers, extra + ",\"payment_method\":\"" + method
                + "\",\"return_url\":\"http://localhost:4321/checkout/result\"", lines))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.summary.grand_total").value((int) expectedTotal)).andReturn();
        long session = Long.parseLong(json(r, "$.data.id"));
        if ("VNPAY".equals(method)) {
            ipn(vnpayCallback(latestCode(session), expectedTotal, true));
        } else if ("VIETQR".equals(method)) {
            sepay("in", expectedTotal, latestCode(session)).andExpect(status().isOk());
        }
        Map<Long, One> out = new HashMap<>();
        for (Map<String, Object> o : jdbc.queryForList("SELECT id, vendor_id FROM orders WHERE checkout_session_id = ?",
                session)) {
            long vendor = ((Number) o.get("vendor_id")).longValue();
            out.put(vendor, new One(((Number) o.get("id")).longValue(), user, vendor, 0, session));
        }
        return out;
    }

    private One buyOne(long expectedTotal, String vouchers, String extra, long... lines) throws Exception {
        return buy("VNPAY", expectedTotal, vouchers, extra, lines).values().iterator().next();
    }

    private void deliver(One o, long shipFee, OffsetDateTime at) {
        shipment(o.orderId(), at.minusDays(1));
        jdbc.update("UPDATE shipment_trackings SET shipping_fee_actual = ?, status = 'DELIVERED' WHERE order_id = ?", shipFee,
                o.orderId());
        delivered(o.orderId(), at);
    }

    private void deliver(One o, long shipFee) {
        deliver(o, shipFee, now().minusDays(1));
    }

    private void release(One o) {
        jdbc.update("UPDATE orders SET status = 'COMPLETED' WHERE id = ?", o.orderId());
        assertThat(new TransactionTemplate(txManager).<Boolean>execute(s -> escrows.releaseNow(o.orderId(), now()))).isTrue();
    }

    /** Khách trả {@code qty} món của dòng có đơn giá {@code price}; lỗi shop, hàng gửi về tới kho. */
    private long returnGoods(One o, long price, int qty, long shipFee) throws Exception {
        long item = jdbc.queryForObject("SELECT id FROM order_items WHERE order_id = ? AND unit_price = ?", Long.class,
                o.orderId(), price);
        var r = createRefund(user, o.orderId(), "RETURN_AND_REFUND", "NOT_AS_DESCRIBED", List.<long[]>of(new long[] {item, qty}),
                imageAndVideo(user), "VNPAY".equals(paymentMethod(o.orderId())) ? null : BANK_JSON, OrderTestData.key())
                .andExpect(status().isCreated()).andReturn();
        long id = Long.parseLong(json(r, "$.data.id"));
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_WITH_RETURN\"}").andExpect(status().isOk());
        jdbc.update("UPDATE shipment_trackings SET status = 'DELIVERED', shipping_fee_actual = ? WHERE refund_request_id = ?",
                shipFee, id);
        returnShipmentEvent(o.orderId(), id, "PICKED_UP");
        returnShipmentEvent(o.orderId(), id, "DELIVERED");
        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
        return id;
    }

    // ===== so kết quả =====

    private long sum(One o, String account) {
        return jdbc.queryForObject("SELECT coalesce(sum(debit - credit), 0) FROM financial_ledger WHERE order_id = ? "
                + "AND account = ?", BigDecimal.class, o.orderId(), account).longValueExact();
    }

    private long profit(One o) {
        return -sum(o, "COMMISSION_REVENUE") - sum(o, "MARKETING_EXPENSE");
    }

    /** Sau khi đơn đóng: shop thực nhận / mất, sàn lãi / lỗ, nợ hãng; ký quỹ về 0, sổ cân, ví khớp. */
    private void assertClosed(One o, long shop, long platform, long carrier) {
        assertThat(-sum(o, "VENDOR_PAYABLE") - sum(o, "VENDOR_RECEIVABLE")).as("shop").isEqualTo(shop);
        assertThat(profit(o)).as("sàn lãi / lỗ").isEqualTo(platform);
        assertThat(-sum(o, "SHIPPING_PAYABLE")).as("nợ hãng").isEqualTo(carrier);
        assertThat(sum(o, "ESCROW_LIABILITY")).as("ký quỹ về 0").isZero();
        assertThat(jdbc.queryForObject("SELECT sum(debit) - sum(credit) FROM financial_ledger WHERE order_id = ?",
                BigDecimal.class, o.orderId())).as("Nợ = Có").isEqualByComparingTo("0");
        assertThat(wallet(o.vendor())).isNotNegative();
        var report = reconciliation.run();
        assertThat(report.hashMismatchVendors()).doesNotContain(o.vendor());
        assertThat(report.sumMismatchVendors()).doesNotContain(o.vendor());
    }

    private long netAmount(One o) {
        return ((BigDecimal) escrow(o.orderId()).get("net_amount")).longValueExact();
    }

    // ===== D1 =====

    @Test
    void d1SimpleOrderThenFullReturn() throws Exception {
        One kept = buyOne(530_000, "{}", "", line(shop(OTHER_PROVINCE), null, 500_000, 1));
        deliver(kept, 30_000);
        release(kept);
        assertClosed(kept, 475_000, 25_000, 30_000);

        One returned = buyOne(530_000, "{}", "", line(shop(OTHER_PROVINCE), null, 500_000, 1));
        deliver(returned, 30_000);
        returnGoods(returned, 500_000, 1, 30_000);
        assertThat(refunded(returned.orderId())).isEqualTo(530_000);
        assertClosed(returned, -60_000, 0, 60_000);
    }

    // ===== D2 =====

    @Test
    void d2ShopThresholdCountsBeforeVoucher() throws Exception {
        for (boolean goesBack : new boolean[] {false, true}) {
            long shop = shop(OTHER_PROVINCE);
            data.freeship(shop, 300_000);
            long v = voucher("SHOP", shop, "FIXED_AMOUNT", 60_000, null, 0, null, null);
            One o = buyOne(290_000, selection(null, null, new long[] {shop, v}), "", line(shop, null, 350_000, 1));
            assertThat(netAmount(o)).isEqualTo(245_500);
            deliver(o, 30_000);
            if (goesBack) {
                returnGoods(o, 350_000, 1, 30_000);
                assertThat(refunded(o.orderId())).isEqualTo(290_000);
                assertClosed(o, -60_000, 0, 60_000);
            } else {
                release(o);
                assertClosed(o, 245_500, 14_500, 30_000);
            }
        }
    }

    // ===== D3 =====

    @Test
    void d3ShopThresholdMeetsFreeshipVoucher() throws Exception {
        long electronics = category(null, "0.04");
        long fashion = category(null, "0.08");
        long f = voucher("FREESHIP", null, "FREESHIP", 30_000, 30_000L, 200_000, electronics, null);

        long shop = shop(OTHER_PROVINCE);
        data.freeship(shop, 300_000);
        One a = buyOne(250_000, selection(null, f), "", line(shop, electronics, 200_000, 1), line(shop, fashion, 50_000, 1));
        assertThat(netAmount(a)).isEqualTo(238_000);
        deliver(a, 30_000);
        returnGoods(a, 50_000, 1, 30_000);   // câu c: trả bóp, giữ điện thoại
        assertThat(refunded(a.orderId())).as("không hoàn ship").isEqualTo(50_000);
        release(a);
        assertClosed(a, 162_000, -22_000, 60_000);

        long shop2 = shop(OTHER_PROVINCE);
        data.freeship(shop2, 300_000);
        One kept = buyOne(250_000, selection(null, f), "", line(shop2, electronics, 200_000, 1),
                line(shop2, fashion, 50_000, 1));
        deliver(kept, 30_000);
        release(kept);
        assertClosed(kept, 238_000, -18_000, 30_000);

        // câu b: thêm voucher shop 10.000 cho điện thoại → còn 190.000, rớt mã freeship, trả đắt hơn
        long shop3 = shop(OTHER_PROVINCE);
        data.freeship(shop3, 300_000);
        long v = voucher("SHOP", shop3, "FIXED_AMOUNT", 10_000, null, 0, electronics, null);
        long phone = line(shop3, electronics, 200_000, 1);
        long wallet = line(shop3, fashion, 50_000, 1);
        call("checkout/preview", body(null, "", phone, wallet)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summary.grand_total").value(250_000));   // tự chọn → bỏ voucher shop
        One worse = buyOne(270_000, selection(null, null, new long[] {shop3, v}), "", phone, wallet);
        deliver(worse, 30_000);
        release(worse);
        assertClosed(worse, 228_400, 11_600, 30_000);
    }

    // ===== D4 =====

    @Test
    void d4SmallOrdersAndVnpay() throws Exception {
        long f = voucher("FREESHIP", null, "FREESHIP", 15_000, 15_000L, 0, null, null);
        long shop = shop(SAME_PROVINCE);
        long v = voucher("SHOP", shop, "FIXED_AMOUNT", 16_000, null, 0, null, null);
        long a = line(shop, null, 20_000, 1);
        String chosen = selection(null, f, new long[] {shop, v});
        call("checkout/preview", body(chosen, "", a)).andExpect(jsonPath("$.data.summary.grand_total").value(4_000))
                .andExpect(jsonPath("$.data.payment_methods[0].is_available").value(false));
        call("checkout-sessions", body(chosen, ",\"payment_method\":\"VNPAY\"", a)).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("GNE-PAY-4221"));
        One o = buy("VIETQR", 4_000, chosen, "", a).get(shop);
        deliver(o, 15_000);
        release(o);
        assertClosed(o, 3_800, -14_800, 15_000);

        long shop2 = shop(SAME_PROVINCE);
        coins(3_000);
        long b = line(shop2, null, 6_000, 1);
        call("checkout/preview", body(selection(null, f), ",\"use_coins\":true", b))
                .andExpect(jsonPath("$.data.summary.grand_total").value(3_000))
                .andExpect(jsonPath("$.data.payment_methods[0].is_available").value(false))
                .andExpect(jsonPath("$.data.payment_methods[0].coin_reduction_needed").value(2_000));
        One fewer = buyOne(5_000, selection(null, f), ",\"use_coins\":true,\"coin_limit\":1000", b);
        deliver(fewer, 15_000);
        release(fewer);
        assertClosed(fewer, 5_700, -15_700, 15_000);
        assertThat(coinBalance()).isEqualTo(2_000);
    }

    // ===== K1 =====

    @Test
    void k1EightyFivePercentCap() throws Exception {
        for (boolean goesBack : new boolean[] {false, true}) {
            newBuyer();
            coins(20_000);
            long shop = shop(SAME_PROVINCE);
            long s = voucher("SHOP", shop, "FIXED_AMOUNT", 50_000, null, 0, null, null);
            long p = voucher("PLATFORM", null, "FIXED_AMOUNT", 50_000, null, 0, null, null);
            One o = buyOne(22_500, selection(p, null, new long[] {shop, s}), ",\"use_coins\":true",
                    line(shop, null, 100_000, 1));
            assertThat(netAmount(o)).isEqualTo(47_500);
            assertThat(coinBalance()).isEqualTo(12_500);
            deliver(o, 15_000);
            if (goesBack) {
                returnGoods(o, 100_000, 1, 15_000);
                assertThat(refunded(o.orderId())).isEqualTo(22_500);
                assertThat(coinBalance()).isEqualTo(20_000);
                assertClosed(o, -30_000, 0, 30_000);
            } else {
                release(o);
                assertClosed(o, 47_500, -40_000, 15_000);
            }
        }
    }

    // ===== K2 =====

    @Test
    void k2OddAmountsReturnedOneByOne() throws Exception {
        for (boolean goesBack : new boolean[] {false, true}) {
            newBuyer();
            coins(5_000);
            long shop = shop(OTHER_PROVINCE);
            long s = voucher("SHOP", shop, "FIXED_AMOUNT", 10_000, null, 0, null, null);
            One o = buyOne(114_999, selection(null, null, new long[] {shop, s}), ",\"use_coins\":true",
                    line(shop, null, 33_333, 3));
            deliver(o, 30_000);
            if (!goesBack) {
                release(o);
                assertClosed(o, 85_499, -500, 30_000);
                continue;
            }
            long[] cash = {28_333, 28_333, 58_333};
            long[] coin = {1_666, 1_667, 1_667};
            for (int i = 0; i < 3; i++) {
                long id = returnGoods(o, 33_333, 1, 30_000);
                assertThat(((Number) rr(id).get("refund_amount")).longValue()).as("tiền lần %d", i + 1).isEqualTo(cash[i]);
                assertThat(((Number) rr(id).get("coin_refund_amount")).longValue()).as("Điểm lần %d", i + 1).isEqualTo(coin[i]);
            }
            assertThat(refunded(o.orderId())).isEqualTo(114_999);
            assertThat(coinBalance()).isEqualTo(5_000);
            assertClosed(o, -120_000, 0, 120_000);
        }
    }

    // ===== K3, K4 =====

    private long shopA;
    private long shopB;
    private long shopC;
    private long p1;
    private long f1;

    /** Đặt "đơn ác mộng" của K3 và kiểm ba câu a, b, c. */
    private Map<Long, One> nightmare() throws Exception {
        long electronics = category(null, "0.05");
        long phones = category(electronics, "0.04");
        long computers = category(electronics, "0.05");
        long baby = category(null, "0.06");
        long fashion = category(null, "0.08");
        long men = category(fashion, null);
        long women = category(fashion, null);
        shopA = shop(OTHER_PROVINCE);
        shopB = shop(OTHER_PROVINCE);
        shopC = shop(SAME_PROVINCE);
        data.freeship(shopB, 300_000);
        jdbc.update("UPDATE vendor_profiles SET commission_rate = 0.03 WHERE user_id = ?", shopB);
        long sa = voucher("SHOP", shopA, "FIXED_AMOUNT", 20_000, null, 0, baby, null);
        voucher("SHOP", shopB, "FIXED_AMOUNT", 20_000, null, 0, fashion, women);
        long sb2 = voucher("SHOP", shopB, "PERCENTAGE", 10, 30_000L, 0, men, null);
        p1 = voucher("PLATFORM", null, "PERCENTAGE", 10, 100_000L, 800_000, electronics, computers);
        long p2 = voucher("PLATFORM", null, "FIXED_AMOUNT", 50_000, null, 1_000_000, baby, null);
        f1 = voucher("FREESHIP", null, "FREESHIP", 40_000, 40_000L, 500_000, null, null);
        coins(60_000);
        long[] lines = {line(shopA, phones, 300_000, 1), line(shopA, computers, 200_000, 1), line(shopA, baby, 1_000_000, 1),
                line(shopB, men, 250_000, 1), line(shopB, women, 150_000, 1), line(shopC, phones, 500_000, 1)};

        // tự chọn: shop B lấy SB2 (25.000) chứ không phải SB1 (20.000)
        call("checkout/preview", body(null, ",\"use_coins\":true", lines)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.shops[?(@.shop.id == %d)].shop_voucher.id"
                        .formatted(data.base().shopIdOf(shopB))).value((int) sb2));
        // P2: Mẹ & Bé sau SA còn 980.000 < 1.000.000
        call("checkout/preview", body(selection(p2, null, new long[] {shopA, sa}), "", lines))
                .andExpect(jsonPath("$.data.summary.platform_discount").value(0));

        Map<Long, One> orders = buy("VNPAY", 2_220_000,
                selection(p1, f1, new long[] {shopA, sa}, new long[] {shopB, sb2}), ",\"use_coins\":true", lines);
        assertThat(coinBalance()).isZero();
        assertLine(orders.get(shopA), 300_000, 0, 30_000, 7_120, 12_000);
        assertLine(orders.get(shopA), 200_000, 0, 0, 5_274, 10_000);
        assertLine(orders.get(shopA), 1_000_000, 20_000, 0, 25_848, 58_800);
        assertLine(orders.get(shopB), 250_000, 25_000, 0, 5_934, 6_750);
        assertLine(orders.get(shopB), 150_000, 0, 0, 3_956, 4_500);
        assertLine(orders.get(shopC), 500_000, 0, 50_000, 11_868, 20_000);
        assertThat(grandTotal(orders.get(shopA).orderId())).isEqualTo(1_415_091);
        assertThat(grandTotal(orders.get(shopB).orderId())).isEqualTo(365_110);
        assertThat(grandTotal(orders.get(shopC).orderId())).isEqualTo(439_799);
        assertThat(netAmount(orders.get(shopA))).isEqualTo(1_399_200);
        assertThat(netAmount(orders.get(shopB))).isEqualTo(333_750);
        assertThat(netAmount(orders.get(shopC))).isEqualTo(480_000);
        return orders;
    }

    private void assertLine(One o, long price, long shop, long platform, long coin, long commission) {
        Map<String, Object> i = jdbc.queryForMap("SELECT shop_discount, platform_discount, coin_discount, commission_amount "
                + "FROM order_items WHERE order_id = ? AND unit_price = ?", o.orderId(), price);
        assertThat(List.of(i.get("shop_discount"), i.get("platform_discount"), i.get("coin_discount"),
                i.get("commission_amount")).stream().map(x -> ((BigDecimal) x).longValue()).toList())
                .as("dòng %d", price).containsExactly(shop, platform, coin, commission);
    }

    @Test
    void k3NightmareOrder() throws Exception {
        Map<Long, One> o = nightmare();
        deliver(o.get(shopA), 30_000);
        deliver(o.get(shopB), 30_000);
        deliver(o.get(shopC), 15_000);
        o.values().forEach(this::release);
        assertClosed(o.get(shopA), 1_399_200, -14_109, 30_000);
        assertClosed(o.get(shopB), 333_750, 1_360, 30_000);
        assertClosed(o.get(shopC), 480_000, -55_201, 15_000);
        assertThat(o.values().stream().mapToLong(this::profit).sum()).isEqualTo(-67_950);
    }

    @Test
    void k4aReturnTheBabyItem() throws Exception {
        One a = nightmare().get(shopA);
        deliver(a, 30_000);
        returnGoods(a, 1_000_000, 1, 30_000);
        assertThat(refunded(a.orderId())).isEqualTo(954_152);
        assertThat(coinBalance()).isEqualTo(25_848);
        release(a);
        assertClosed(a, 448_000, -47_061, 60_000);
    }

    @Test
    void k4bReturnAllOfOrderC() throws Exception {
        One c = nightmare().get(shopC);
        deliver(c, 15_000);
        returnGoods(c, 500_000, 1, 15_000);
        assertThat(refunded(c.orderId())).isEqualTo(439_799);
        assertThat(coinBalance()).isEqualTo(11_868);
        assertClosed(c, -30_000, 0, 30_000);
    }

    @Test
    void k4cCancelOrderCBeforeHandover() throws Exception {
        Map<Long, One> o = nightmare();
        cancel(user, o.get(shopC).orderId(), "CHANGE_ADDRESS", null).andExpect(status().isOk());
        assertThat(refunded(o.get(shopC).orderId())).isEqualTo(439_799);
        assertThat(coinBalance()).isEqualTo(11_868);
        assertClosed(o.get(shopC), 0, 0, 0);
        // đơn A giữ nguyên 30.000 của P1; lượt P1, F1 chưa trả vì đơn A, B còn
        assertLine(o.get(shopA), 300_000, 0, 30_000, 7_120, 12_000);
        assertThat(jdbc.queryForList("SELECT used_count FROM vouchers WHERE id IN (?, ?)", Integer.class, p1, f1))
                .containsExactly(1, 1);
    }

    @Test
    void k4dReturnB2KeepsShopFreeship() throws Exception {
        One b = nightmare().get(shopB);
        deliver(b, 30_000);
        returnGoods(b, 150_000, 1, 30_000);
        assertThat(refunded(b.orderId())).isEqualTo(146_044);
        assertThat(coinBalance()).isEqualTo(3_956);
        release(b);
        assertClosed(b, 158_250, 816, 60_000);
    }

    // ===== K5 =====

    @Test
    void k5CarrierBrokeTheGoods() throws Exception {
        One o = buyOne(530_000, "{}", "", line(shop(OTHER_PROVINCE), null, 500_000, 1));
        deliver(o, 30_000);
        long id = openRefund(o, "REFUND_ONLY", 1, "DAMAGED_IN_TRANSIT");
        seller(o.vendor(), id, "escalate", null).andExpect(status().isOk());
        admin(staffToken("HANDLE_DISPUTE"), "/disputes/" + id + "/resolve",
                "{\"outcome\":\"CARRIER_FAULT\",\"verdict\":\"Vỡ do hãng\"}").andExpect(status().isOk());
        assertThat(refunded(o.orderId())).isEqualTo(530_000);
        assertClosed(o, 475_000, 25_000, 30_000);
        long claim = sum(o, "CARRIER_CLAIM_RECEIVABLE");
        assertThat(claim).isEqualTo(530_000);
        assertThat(profit(o) + 500_000 - claim).as("hãng đền 500.000").isEqualTo(-5_000);
        assertThat(profit(o) - claim).as("hãng không đền").isEqualTo(-505_000);
    }

    // ===== K6 =====

    @Test
    void k6CodRefused() throws Exception {
        One o = buy("COD", 530_000, "{}", "", line(shop(OTHER_PROVINCE), null, 500_000, 1)).values().iterator().next();
        shipment(o.orderId(), now().minusDays(1));
        jdbc.update("UPDATE shipment_trackings SET shipping_fee_actual = 30000, status = 'RETURNED' WHERE order_id = ?",
                o.orderId());
        jdbc.update("UPDATE orders SET status = 'RETURNED_AWAITING_ACTION', return_decision_due_at = ? WHERE id = ?",
                now().plusHours(48), o.orderId());
        mvc.perform(post("/api/v1/seller/orders/" + o.orderId() + "/confirm-return-refund")
                .header(HttpHeaders.AUTHORIZATION, vendorAuth(o.vendor()))).andExpect(status().isOk());
        assertThat(refunded(o.orderId())).isZero();
        assertClosed(o, 0, -60_000, 60_000);
    }

    // ===== K7 =====

    @Test
    void k7CheapGoodsWithSellerPaidShipping() throws Exception {
        long shop = shop(OTHER_PROVINCE);
        long l = line(shop, null, 20_000, 1);
        jdbc.update("UPDATE products SET shipping_payer = 'SELLER' WHERE vendor_id = ?", shop);
        One o = buyOne(20_000, "{}", "", l);
        assertThat(netAmount(o)).isZero();
        deliver(o, 30_000);
        release(o);
        assertClosed(o, 0, -10_000, 30_000);
    }

    // ===== K8 =====

    @Test
    void k8Deadlines() throws Exception {
        One o = buyOne(530_000, "{}", "", line(shop(OTHER_PROVINCE), null, 500_000, 1));
        OffsetDateTime deliveredAt = now();                       // "10/03 09:00"
        deliver(o, 30_000, deliveredAt);
        clock.advance(Duration.ofDays(6).plusHours(11));          // 16/03 20:00 — còn trong hạn 17/03 09:00
        long id = openRefund(o, "RETURN_AND_REFUND", 1, "NOT_AS_DESCRIBED");

        clock.advance(Duration.ofHours(14));                      // 17/03 10:00 — quá 7 ngày nhưng ký quỹ đang khóa
        autoComplete.run();
        assertThat(orderStatus(o.orderId())).isNotEqualTo("COMPLETED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("DISPUTED");

        clock.advance(Duration.ofHours(33).plusMinutes(59));      // 18/03 19:59
        deadlines.run();
        assertThat(rrStatus(id)).isEqualTo("REQUESTED");
        clock.advance(Duration.ofMinutes(16));                    // 18/03 20:15 — lượt quét sau hạn 48 giờ
        deadlines.run();
        assertThat(rrStatus(id)).isEqualTo("AWAITING_RETURN_SHIPMENT");

        clock.advance(Duration.ofDays(7).minusMinutes(1));        // chưa hết 7 ngày gửi hàng
        deadlines.run();
        assertThat(rrStatus(id)).isEqualTo("AWAITING_RETURN_SHIPMENT");
        clock.advance(Duration.ofMinutes(2));
        deadlines.run();
        assertThat(rrStatus(id)).isEqualTo("RETURN_FAILED");
        assertThat(refunded(o.orderId())).isZero();
        assertThat(orderStatus(o.orderId())).isEqualTo("COMPLETED");
        new TransactionTemplate(txManager).executeWithoutResult(s -> escrows.releaseNow(o.orderId(), now()));
        assertClosed(o, 475_000, 25_000, 30_000);
    }

    /** Quá 7 ngày kể từ lúc giao thì không gửi yêu cầu được nữa. */
    @Test
    void k8TooLateToAsk() throws Exception {
        One o = buyOne(530_000, "{}", "", line(shop(OTHER_PROVINCE), null, 500_000, 1));
        deliver(o, 30_000, now());
        clock.advance(Duration.ofDays(7).plusMinutes(1));
        createRefund(user, o.orderId(), "REFUND_ONLY", "DEFECTIVE", List.<long[]>of(new long[] {itemId(o.orderId()), 1}),
                imageAndVideo(user), null, OrderTestData.key()).andExpect(status().is4xxClientError());
    }

    // ===== K9 / K10 — thất lạc chiều đi (policy 10.6, mục 16; plan sửa sổ cái L09.01) =====

    /** Hãng báo mất kiện khi đang giao, nhân viên xác nhận; trả id khoản đòi hãng. */
    private long lose(One o) throws Exception {
        shipment(o.orderId(), now().minusDays(1));
        jdbc.update("UPDATE shipment_trackings SET shipping_fee_actual = 30000 WHERE order_id = ?", o.orderId());
        setStatus(o.orderId(), "DELIVERING");
        carrier.apply(CarrierType.GHN, "GHN" + o.orderId(), "lost", now(), "Kho", "lost");
        long claim = jdbc.queryForObject("SELECT id FROM carrier_claims WHERE order_id = ?", Long.class, o.orderId());
        mvc.perform(post("/api/v1/admin/carrier-claims/" + claim + "/confirm")
                .header(HttpHeaders.AUTHORIZATION, staffToken("HANDLE_DISPUTE")).header("Idempotency-Key", "k-lost-" + claim))
                .andExpect(status().isOk());
        return claim;
    }

    /** Hãng chuyển {@code amount} đền khoản {@code claim}; trả số sàn ghi lỗ (Nợ − Có của Carrier Loss) trong phiếu. */
    private long compensate(long claim, long amount) throws Exception {
        String content = "HANG DEN BU K " + claim;
        sepay("in", amount, content).andExpect(status().isOk());
        long tx = jdbc.queryForObject("SELECT id FROM bank_transactions WHERE content = ? ORDER BY id DESC LIMIT 1",
                Long.class, content);
        String code = json(mvc.perform(post("/api/v1/admin/settlements")
                        .header(HttpHeaders.AUTHORIZATION, staffToken("PROCESS_PAYOUT")).header("Idempotency-Key", "k-" + claim)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"kind\":\"CARRIER_COMPENSATION\","
                                + "\"bank_transaction_id\":" + tx + ",\"allocations\":[{\"claim_id\":" + claim
                                + ",\"amount\":" + amount + "}],\"accept_shortfall\":true}"))
                .andExpect(status().isOk()).andReturn(), "$.data.code");
        assertThat(jdbc.queryForObject("SELECT status FROM carrier_claims WHERE id = ?", String.class, claim))
                .isEqualTo("SETTLED");
        return ledger(code, "CARRIER_LOSS_EXPENSE", false) - ledger(code, "CARRIER_LOSS_EXPENSE", true);
    }

    @Test
    void k9LostCodParcel() throws Exception {
        One o = buy("COD", 530_000, "{}", "", line(shop(OTHER_PROVINCE), null, 500_000, 1)).values().iterator().next();
        long claim = lose(o);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refund_requests WHERE order_id = ?", Integer.class,
                o.orderId())).as("khách chưa trả gì").isZero();
        assertClosed(o, 475_000, 25_000, 30_000);
        assertThat(sum(o, "CARRIER_CLAIM_RECEIVABLE")).isEqualTo(530_000);
        long loss = compensate(claim, 500_000);
        assertThat(loss).isEqualTo(30_000);
        assertThat(profit(o) - loss).as("hãng đền 500.000").isEqualTo(-5_000);
        assertThat(profit(o) - 530_000).as("hãng không đền").isEqualTo(-505_000);
    }

    @Test
    void k10LostParcelWithVoucherAndPoints() throws Exception {
        coins(20_000);
        long p = voucher("PLATFORM", null, "FIXED_AMOUNT", 50_000, null, 0, null, null);
        One o = buyOne(460_000, selection(p, null), ",\"use_coins\":true,\"coin_limit\":20000",
                line(shop(OTHER_PROVINCE), null, 500_000, 1));
        assertThat(coinBalance()).isZero();
        long claim = lose(o);
        assertThat(refunded(o.orderId())).as("khách nhận lại tiền đã trả").isEqualTo(460_000);
        assertThat(coinBalance()).as("Điểm trả lại").isEqualTo(20_000);
        assertClosed(o, 475_000, -45_000, 30_000);
        assertThat(sum(o, "CARRIER_CLAIM_RECEIVABLE")).isEqualTo(460_000);
        long loss = compensate(claim, 530_000);
        assertThat(loss).isEqualTo(-70_000);                                 // đền dư so với khoản đã ứng
        assertThat(profit(o) - loss).as("hãng đền 530.000").isEqualTo(25_000);
        assertThat(profit(o) + 500_000 - 460_000).as("hãng đền 500.000").isEqualTo(-5_000);
        assertThat(profit(o) - 460_000).as("hãng không đền").isEqualTo(-505_000);
    }
}
