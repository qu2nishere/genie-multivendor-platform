package com.genie.shipping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.common.domain.UserRole;
import com.genie.payment.PaymentTestSupport;
import com.genie.payment.escrow.application.EscrowFacade;
import com.genie.support.OrderTestData.Sku;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Sổ phí ship khi hủy, giao thất bại, giao lại, shop chịu ship quá mức (policy 5.2, 10.3, 10.5 — bài K4c, K6, K7; plan
 * 2026-12-22 P06.07). Mỗi ca kiểm: nợ hãng ghi sổ = tổng phí vận đơn, sổ cân, sàn lãi / lỗ đúng.
 */
@TestPropertySource(properties = {"GHN_WEBHOOK_SECRET=c4-test", "CARRIER_MODE=stub"})
class ShippingLedgerIT extends PaymentTestSupport {

    private static final long SHIP = 30_000;

    @Autowired EscrowFacade escrows;
    @Autowired PlatformTransactionManager txManager;

    private Long voucher;
    private int step;

    private record Placed(long shop, long orderId, long session, long total) {
    }

    @AfterEach
    void disableVoucher() {
        if (voucher != null) {
            jdbc.update("UPDATE vouchers SET is_active = FALSE WHERE id = ?", voucher);   // voucher sàn: đừng rơi vào test khác
        }
    }

    /** Đơn một món, ship liên tỉnh 30.000đ. */
    private Placed order(String method, long price, boolean shopPaysShipping) throws Exception {
        long buyer = buyer();
        long address = data.address(buyer, 79, "26740", true);
        long shop = data.shop();
        data.pickup(shop, 1, "00001");
        Sku sku = data.sku(shop, price, 9);
        if (shopPaysShipping) {
            data.freeship(shop, 1);
        }
        var res = mvc.perform(post("/api/v1/me/checkout-sessions").header("Authorization", auth(buyer))
                .header("Idempotency-Key", "o" + ++step + "-" + buyer).contentType("application/json")
                .content("{\"cart_item_ids\":[" + addLine(buyer, sku.variantId(), 1) + "],\"address_id\":" + address
                        + ",\"payment_method\":\"" + method + "\",\"return_url\":\"http://localhost:4321/checkout/result\""
                        + ",\"vouchers\":{" + (voucher == null ? "" : "\"platform_voucher_id\":null,\"freeship_voucher_id\":" + voucher
                        + ",\"shop_vouchers\":[]") + "}}"))
                .andExpect(status().isCreated()).andReturn();
        long session = Long.parseLong(json(res, "$.data.id"));
        long total = Long.parseLong(json(res, "$.data.summary.grand_total"));
        if ("VNPAY".equals(method)) {
            ipn(vnpayCallback(latestCode(session), total, true));
        }
        long id = jdbc.queryForObject("SELECT id FROM orders WHERE checkout_session_id = ?", Long.class, session);
        return new Placed(shop, id, session, total);
    }

    private String seller(long shop) {
        return "Bearer " + jwtService.issue(shop, UserRole.VENDOR, 1L).token();
    }

    private void step(Placed p, String action) throws Exception {
        mvc.perform(post("/api/v1/seller/orders/" + p.orderId() + action).header("Authorization", seller(p.shop())))
                .andExpect(status().isOk());
    }

    private String waybill(Placed p) throws Exception {
        String carrier = jdbc.queryForObject("SELECT shipping_carrier FROM orders WHERE id = ?", String.class, p.orderId());
        return json(mvc.perform(post("/api/v1/seller/orders/" + p.orderId() + "/shipments")
                .header("Authorization", seller(p.shop())).header("Idempotency-Key", "k" + ++step + "-" + p.orderId())
                .contentType("application/json").content("{\"carrier\":\"" + carrier + "\"}"))
                .andExpect(status().isCreated()).andReturn(), "$.data.tracking_code");
    }

    private String handOver(Placed p) throws Exception {
        step(p, "/confirm");
        step(p, "/prepare");
        return waybill(p);
    }

    /** Hãng báo hành trình — phát thẳng sự kiện qua webhook GHN chỉ đúng cho đơn GHN, nên đổi hãng của vận đơn thử. */
    private void webhook(String tracking, String status, int minute) throws Exception {
        jdbc.update("UPDATE shipment_trackings SET carrier_type = 'GHN' WHERE tracking_code = ?", tracking);
        Instant at = clock.instant().truncatedTo(ChronoUnit.SECONDS).plus(minute, ChronoUnit.MINUTES);
        mvc.perform(post("/api/v1/shipping/GHN/webhook/c4-test").contentType("application/json")
                .content("{\"OrderCode\":\"" + tracking + "\",\"Status\":\"" + status + "\",\"Time\":\"" + at + "\"}"))
                .andExpect(status().isOk());
    }

    private void returnToShop(String tracking) throws Exception {
        webhook(tracking, "picked", 0);
        webhook(tracking, "delivery_fail", 1);
        webhook(tracking, "returned", 2);
    }

    private void release(Placed p) {
        jdbc.update("UPDATE orders SET status = 'COMPLETED' WHERE id = ?", p.orderId());
        assertThat(new TransactionTemplate(txManager).<Boolean>execute(s -> escrows.releaseNow(p.orderId(),
                OffsetDateTime.now(clock)))).isTrue();
    }

    private long net(Placed p, String account) {
        return jdbc.queryForObject("SELECT coalesce(sum(debit - credit), 0) FROM financial_ledger WHERE order_id = ? "
                + "AND account = ?", BigDecimal.class, p.orderId(), account).longValueExact();
    }

    /** Lãi / lỗ của sàn theo sổ: hoa hồng − chi phí sàn chịu. */
    private long platformProfit(Placed p) {
        return -net(p, "COMMISSION_REVENUE") - net(p, "MARKETING_EXPENSE");
    }

    private void assertBooks(Placed p, long carrierTotal, long profit) {
        assertThat(-net(p, "SHIPPING_PAYABLE")).as("nợ hãng = tổng phí vận đơn").isEqualTo(carrierTotal);
        assertThat(platformProfit(p)).as("sàn lãi / lỗ").isEqualTo(profit);
        assertThat(net(p, "ESCROW_LIABILITY")).as("ký quỹ về 0").isZero();
        assertThat(jdbc.queryForObject("SELECT coalesce(sum(debit - credit), 0) FROM financial_ledger WHERE order_id = ?",
                BigDecimal.class, p.orderId())).isEqualByComparingTo("0");
    }

    private long shopReceived(Placed p) {
        return -net(p, "VENDOR_PAYABLE");
    }

    // ===== K4c — hủy trước khi giao =====

    @Test
    void cancellingBeforeHandoverErasesShippingPayable() throws Exception {
        voucher = freeshipVoucher(20_000);
        Placed p = order("VNPAY", 500_000, false);
        assertThat(p.total()).isEqualTo(500_000 + SHIP - 20_000);
        assertThat(-net(p, "SHIPPING_PAYABLE")).isEqualTo(SHIP);
        mvc.perform(post("/api/v1/seller/orders/" + p.orderId() + "/reject").header("Authorization", seller(p.shop()))
                .contentType("application/json").content("{\"reason_code\":\"OUT_OF_STOCK\"}")).andExpect(status().isOk());
        assertBooks(p, 0, 0);
        assertThat(net(p, "GATEWAY_CLEARING")).as("khách nhận lại đủ").isZero();
    }

    // ===== K6 — COD không nhận hàng =====

    @Test
    void refusedCodCostsThePlatformBothLegs() throws Exception {
        Placed p = order("COD", 500_000, false);
        returnToShop(handOver(p));
        step(p, "/confirm-return-refund");
        assertBooks(p, 2 * SHIP, -2 * SHIP);
        assertThat(shopReceived(p)).isZero();
    }

    /** Trước đây đơn shop tự miễn ship không ghi khoản lỗ nào vì phí khách trả bằng 0. */
    @Test
    void refusedCodWithShopFreeshipIsBookedToo() throws Exception {
        Placed p = order("COD", 500_000, true);
        assertThat(p.total()).isEqualTo(500_000);
        returnToShop(handOver(p));
        step(p, "/confirm-return-refund");
        assertBooks(p, 2 * SHIP, -2 * SHIP);
    }

    // ===== Đơn trả trước giao thất bại =====

    @Test
    void failedPrepaidDeliveryBooksTheReturnLeg() throws Exception {
        for (boolean shopPays : new boolean[] {false, true}) {
            Placed p = order("VNPAY", 500_000, shopPays);
            returnToShop(handOver(p));
            step(p, "/confirm-return-refund");
            assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE id = ?", String.class, p.orderId()))
                    .isEqualTo("REFUNDED");
            assertBooks(p, 2 * SHIP, -2 * SHIP);
            assertThat(net(p, "GATEWAY_CLEARING")).isZero();
            assertThat(shopReceived(p)).isZero();
        }
    }

    // ===== K7 — shop chịu ship quá tiền hàng =====

    @Test
    void platformCoversShippingTheShopCannotAfford() throws Exception {
        Placed p = order("VNPAY", 20_000, true);
        assertThat(p.total()).isEqualTo(20_000);
        mvc.perform(get("/api/v1/seller/orders/" + p.orderId()).header("Authorization", seller(p.shop())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.money.gross_amount").value(20_000))
                .andExpect(jsonPath("$.data.money.commission").value(1_000))
                .andExpect(jsonPath("$.data.money.shop_shipping").value(19_000))
                .andExpect(jsonPath("$.data.money.net_amount").value(0));
        webhook(handOver(p), "delivered", 5);
        release(p);
        assertThat(shopReceived(p)).isZero();
        assertBooks(p, SHIP, -10_000);
    }

    @Test
    void ordinaryOrderHasNoExtraShippingCost() throws Exception {
        Placed p = order("VNPAY", 500_000, false);
        webhook(handOver(p), "delivered", 5);
        release(p);
        assertThat(shopReceived(p)).isEqualTo(475_000);
        assertBooks(p, SHIP, 25_000);
    }

    // ===== Giao lại: shop chịu lượt giao lại, sàn chịu lượt hoàn về =====

    @Test
    void redeliveredOnceThenTwice() throws Exception {
        for (int failures = 1; failures <= 2; failures++) {
            Placed p = order("VNPAY", 500_000, false);
            String tracking = handOver(p);
            for (int i = 0; i < failures; i++) {
                returnToShop(tracking);
                step(p, "/redeliver");
                tracking = waybill(p);
            }
            webhook(tracking, "delivered", 30);
            release(p);
            assertThat(shopReceived(p)).isEqualTo(475_000 - failures * SHIP);
            assertBooks(p, SHIP + failures * 2 * SHIP, 25_000 - failures * SHIP);
        }
    }

    /** Freeship sàn chỉ cho lần thử này; tắt lại sau test. */
    private long freeshipVoucher(long cap) {
        return jdbc.queryForObject("""
                INSERT INTO vouchers (title, code, type, discount_type, discount_value, max_discount_cap, min_order_value,
                                      usage_limit, usage_per_user, valid_from, valid_to, scope, sponsor_type,
                                      priority, used_count, is_active, version, total_discount_used)
                VALUES ('Freeship thử', ?, 'FREESHIP', 'FREESHIP', 0, ?, 0, 100, 5, ?, ?, 'ALL', 'PLATFORM', 3, 0, TRUE, 0, 0)
                RETURNING id""", Long.class, "LG" + System.nanoTime() % 1_000_000_000L, cap,
                OffsetDateTime.now(clock).minusDays(1), OffsetDateTime.now(clock).plusDays(30));
    }
}
