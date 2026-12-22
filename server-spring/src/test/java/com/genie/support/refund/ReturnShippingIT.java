package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.payment.escrow.application.EscrowFacade;
import com.genie.payment.ledger.application.LedgerReconciliationJob;
import com.genie.payment.event.PaymentRefundSucceededEvent;
import com.genie.payment.wallet.application.WalletPoster;
import com.genie.support.OrderTestData.Sku;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Ai có lỗi người đó chịu ship khi trả hàng (policy 11.4 — bài D1b, D2b, K2b, K5; plan 2026-12-22 P07.10). Ship 30.000đ mỗi
 * lượt, hoa hồng 5%. Mỗi ca kiểm: tiền shop, lãi / lỗ của sàn, nợ hãng, sổ cân, ví khớp giao dịch.
 */
class ReturnShippingIT extends RefundTestSupport {

    private static final long SHIP = 30_000;

    @Autowired EscrowFacade escrows;
    @Autowired WalletPoster wallets;
    @Autowired LedgerReconciliationJob reconciliation;

    private One order(String method, long price, int qty, boolean shopPaysShipping, Long existingShop) throws Exception {
        long u = buyer();
        long addr = data.address(u, 79, "26740", true);
        long shop = existingShop == null ? data.shop() : existingShop;
        data.pickup(shop, 1, "00001");
        if (shopPaysShipping) {
            data.freeship(shop, 1);
        }
        Sku sku = data.sku(shop, price, 50);
        long line = addLine(u, sku.variantId(), qty);
        var r = place(u, addr, method, line).andExpect(status().isCreated()).andReturn();
        long session = Long.parseLong(json(r, "$.data.id"));
        long total = Long.parseLong(json(r, "$.data.summary.grand_total"));
        assertThat(total).isEqualTo(price * qty + (shopPaysShipping ? 0 : SHIP));
        if ("VNPAY".equals(method)) {
            ipn(vnpayCallback(latestCode(session), total, true));
        }
        long orderId = jdbc.queryForObject("SELECT id FROM orders WHERE checkout_session_id = ?", Long.class, session);
        shipment(orderId, now().minusDays(2));
        jdbc.update("UPDATE shipment_trackings SET shipping_fee_actual = ?, status = 'DELIVERED' WHERE order_id = ?", SHIP,
                orderId);
        delivered(orderId, now().minusDays(1));
        return new One(orderId, u, shop, sku.variantId(), session);
    }

    private One order(long price, int qty) throws Exception {
        return order("VNPAY", price, qty, false, null);
    }

    /** Shop đồng ý, hàng về tới shop → hoàn tiền. */
    private long returnGoods(One o, int qty) throws Exception {
        long id = openRefund(o, "RETURN_AND_REFUND", qty);
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_WITH_RETURN\"}").andExpect(status().isOk());
        goodsBack(o, id);
        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
        return id;
    }

    private void goodsBack(One o, long id) {
        jdbc.update("UPDATE shipment_trackings SET status = 'DELIVERED', shipping_fee_actual = ? WHERE refund_request_id = ?",
                SHIP, id);
        returnShipmentEvent(o.orderId(), id, "PICKED_UP");
        returnShipmentEvent(o.orderId(), id, "DELIVERED");
    }

    private boolean release(One o) {
        jdbc.update("UPDATE orders SET status = 'COMPLETED' WHERE id = ?", o.orderId());
        return new TransactionTemplate(txManager).<Boolean>execute(s -> escrows.releaseNow(o.orderId(),
                OffsetDateTime.now(clock)));
    }

    private long net(One o, String account) {
        return jdbc.queryForObject("SELECT coalesce(sum(debit - credit), 0) FROM financial_ledger WHERE order_id = ? "
                + "AND account = ?", BigDecimal.class, o.orderId(), account).longValueExact();
    }

    private long profit(One o) {
        return -net(o, "COMMISSION_REVENUE") - net(o, "MARKETING_EXPENSE");
    }

    /** Shop thực nhận (+) hoặc mất (−) trên đơn này, tính cả nợ. */
    private long shopResult(One o) {
        return -net(o, "VENDOR_PAYABLE") - net(o, "VENDOR_RECEIVABLE");
    }

    private void assertBooks(One o, long shop, long platform, long carrier) {
        assertThat(shopResult(o)).as("shop").isEqualTo(shop);
        assertThat(profit(o)).as("sàn lãi / lỗ").isEqualTo(platform);
        assertThat(-net(o, "SHIPPING_PAYABLE")).as("nợ hãng").isEqualTo(carrier);
        assertThat(net(o, "ESCROW_LIABILITY")).as("ký quỹ về 0").isZero();
        assertWalletSound(o.vendor());
    }

    private void assertWalletSound(long vendor) {
        assertThat(wallet(vendor)).isNotNegative();
        var report = reconciliation.run();
        assertThat(report.hashMismatchVendors()).doesNotContain(vendor);
        assertThat(report.sumMismatchVendors()).doesNotContain(vendor);
    }

    private long debt(long vendor) {
        return jdbc.queryForObject("SELECT coalesce(sum(remaining), 0) FROM vendor_debts WHERE vendor_id = ?",
                BigDecimal.class, vendor).longValueExact();
    }

    // ===== D1b, D2b =====

    @Test
    void returningTheWholeOrderChargesTheShopBothLegs() throws Exception {
        One o = order(500_000, 1);
        long id = returnGoods(o, 1);
        assertThat(refunded(o.orderId())).isEqualTo(530_000);
        assertThat(rr(id).get("at_fault_party")).isEqualTo("VENDOR");
        assertThat((BigDecimal) rr(id).get("return_shipping_fee")).isEqualByComparingTo("30000");
        assertThat((BigDecimal) rr(id).get("outbound_shipping_charge")).isEqualByComparingTo("30000");
        assertThat(debt(o.vendor())).isEqualTo(60_000);
        assertBooks(o, -60_000, 0, 60_000);
    }

    @Test
    void shopFundedShippingIsChargedOnce() throws Exception {
        One o = order("VNPAY", 290_000, 1, true, null);
        returnGoods(o, 1);
        assertThat(refunded(o.orderId())).isEqualTo(290_000);
        assertBooks(o, -60_000, 0, 60_000);
    }

    // ===== Trả một phần, trả ba lần (K2b) =====

    @Test
    void partialReturnOnlyChargesTheReturnLegFromEscrow() throws Exception {
        One o = order(100_000, 3);
        returnGoods(o, 1);
        assertThat(refunded(o.orderId())).isEqualTo(100_000);
        assertThat(((BigDecimal) escrow(o.orderId()).get("net_amount")).longValue()).isEqualTo(160_000);
        assertThat(release(o)).isTrue();
        assertThat(wallet(o.vendor())).isEqualByComparingTo("160000");   // 200.000 − 10.000 − 30.000
        assertThat(debt(o.vendor())).isZero();
        assertBooks(o, 160_000, 10_000, 60_000);
    }

    @Test
    void threeReturnsChargeOneOutboundAndThreeReturnLegs() throws Exception {
        One o = order(33_333, 3);
        for (int i = 0; i < 3; i++) {
            returnGoods(o, 1);
        }
        assertThat(refunded(o.orderId())).isEqualTo(grandTotal(o.orderId()));
        assertBooks(o, -120_000, 0, 120_000);
        assertThat(debt(o.vendor())).isEqualTo(120_000);
    }

    @Test
    void refundWithoutSendingGoodsBackOnlyChargesOutbound() throws Exception {
        One o = order(200_000, 1);
        long id = openRefund(o, "REFUND_ONLY", 1);
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
        assertBooks(o, -30_000, 0, 30_000);
    }

    /** Webhook hãng không tới, shop bấm "đã nhận": vẫn tính lượt về. */
    @Test
    void confirmingReceiptByHandStillChargesTheReturnLeg() throws Exception {
        One o = order(200_000, 1);
        long id = openRefund(o, "RETURN_AND_REFUND", 1);
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_WITH_RETURN\"}").andExpect(status().isOk());
        jdbc.update("UPDATE shipment_trackings SET shipping_fee_actual = ? WHERE refund_request_id = ?", SHIP, id);
        seller(o.vendor(), id, "confirm-return-received", null).andExpect(status().isOk());
        assertBooks(o, -60_000, 0, 60_000);
    }

    // ===== Nguồn thu: ví trước, nợ sau, trừ nợ khi giải ngân =====

    @Test
    void walletPaysFirstThenDebtIsTakenFromLaterReleases() throws Exception {
        One paid = order(42_000, 1);
        release(paid);
        assertThat(wallet(paid.vendor())).isEqualByComparingTo("39900");

        One returned = order("VNPAY", 500_000, 1, false, paid.vendor());
        returnGoods(returned, 1);
        assertThat(wallet(paid.vendor())).isEqualByComparingTo("0");
        assertThat(debt(paid.vendor())).isEqualTo(20_100);
        assertBooks(returned, -60_000, 0, 60_000);

        One small = order("VNPAY", 10_000, 1, false, paid.vendor());
        release(small);   // 9.500 → trừ hết vào nợ
        assertThat(wallet(paid.vendor())).isEqualByComparingTo("0");
        assertThat(debt(paid.vendor())).isEqualTo(10_600);

        One big = order("VNPAY", 100_000, 1, false, paid.vendor());
        release(big);
        assertThat(wallet(paid.vendor())).isEqualByComparingTo("84400");   // 95.000 − 10.600
        assertThat(debt(paid.vendor())).isZero();
        assertThat(jdbc.queryForObject("SELECT status FROM vendor_debts WHERE order_id = ?", String.class,
                returned.orderId())).isEqualTo("SETTLED");
        assertThat(jdbc.queryForObject("SELECT coalesce(sum(debit - credit), 0) FROM financial_ledger WHERE vendor_id = ? "
                + "AND account = 'VENDOR_RECEIVABLE'", BigDecimal.class, paid.vendor())).isEqualByComparingTo("0");
        assertWalletSound(paid.vendor());
    }

    @Test
    void moneyWaitingForWithdrawalIsNotTouched() throws Exception {
        One paid = order(100_000, 1);
        release(paid);
        One returned = order("VNPAY", 500_000, 1, false, paid.vendor());
        new TransactionTemplate(txManager).executeWithoutResult(s -> wallets.holdForWithdrawal(paid.vendor(),
                BigDecimal.valueOf(90_000)));
        returnGoods(returned, 1);
        assertThat(wallet(paid.vendor())).isEqualByComparingTo("90000");
        assertThat(debt(paid.vendor())).isEqualTo(55_000);
    }

    @Test
    void twoReturnsAtTheSameTimeNeverOverdrawTheWallet() throws Exception {
        One paid = order(100_000, 1);
        release(paid);   // ví 95.000
        One a = order("VNPAY", 500_000, 1, false, paid.vendor());
        One b = order("VNPAY", 500_000, 1, false, paid.vendor());
        List<long[]> open = List.of(new long[] {approve(a), 0}, new long[] {approve(b), 1});
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<?>> work = open.stream().<Future<?>>map(x -> pool.submit(() -> {
            go.await();
            goodsBack(x[1] == 0 ? a : b, x[0]);
            return null;
        })).toList();
        go.countDown();
        for (Future<?> f : work) {
            f.get();
        }
        pool.shutdown();
        assertThat(wallet(paid.vendor())).isEqualByComparingTo("0");
        assertThat(debt(paid.vendor())).isEqualTo(25_000);   // 120.000 − 95.000
        assertBooks(a, -60_000, 0, 60_000);
        assertBooks(b, -60_000, 0, 60_000);
    }

    private long approve(One o) throws Exception {
        long id = openRefund(o, "RETURN_AND_REFUND", 1);
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_WITH_RETURN\"}").andExpect(status().isOk());
        return id;
    }

    @Test
    void replayingTheRefundEventDoesNotChargeAgain() throws Exception {
        One o = order(500_000, 1);
        long id = returnGoods(o, 1);
        long pr = ((Number) paymentRefund(id).get("id")).longValue();
        new TransactionTemplate(txManager).executeWithoutResult(s -> publisher.publishEvent(
                new PaymentRefundSucceededEvent(pr, id, 530_000, "VNPAY_API", "X", null, now())));
        assertThat(debt(o.vendor())).isEqualTo(60_000);
        assertBooks(o, -60_000, 0, 60_000);
    }

    // ===== Lỗi hãng: sàn xác nhận trước (Q4), shop vẫn nhận đủ (K5) =====

    @Test
    void shopAgreeingToCarrierFaultWaitsForThePlatform() throws Exception {
        One o = order(500_000, 1);
        long id = openRefund(o, "REFUND_ONLY", 1, "DAMAGED_IN_TRANSIT");
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DISPUTED"));
        assertThat(rr(id).get("escalated_by")).isEqualTo("VENDOR");
        assertThat(paymentRefund(id)).isNull();

        admin(staffToken("HANDLE_DISPUTE"), "/disputes/" + id + "/resolve",
                "{\"outcome\":\"CARRIER_FAULT\",\"verdict\":\"Hộp móp do hãng\"}").andExpect(status().isOk());
        assertThat(refunded(o.orderId())).isEqualTo(530_000);
        assertThat(rr(id).get("at_fault_party")).isEqualTo("CARRIER");
        assertThat(net(o, "CARRIER_CLAIM_RECEIVABLE")).isEqualTo(530_000);
        assertThat(wallet(o.vendor())).isEqualByComparingTo("475000");
        assertBooks(o, 475_000, 25_000, 30_000);
    }

    @Test
    void silentShopOnCarrierFaultGoesToThePlatformToo() throws Exception {
        One o = order(120_000, 1);
        long id = openRefund(o, "REFUND_ONLY", 1, "NOT_RECEIVED");
        deadlines.run();
        assertThat(rrStatus(id)).as("chưa hết 48 giờ").isEqualTo("REQUESTED");
        clock.advance(Duration.ofHours(49));
        deadlines.run();
        assertThat(rrStatus(id)).isEqualTo("DISPUTED");
        assertThat(rr(id).get("escalated_by")).isEqualTo("SYSTEM");
        assertThat(paymentRefund(id)).isNull();
    }

    /** Sàn kết luận lỗi shop dù khách chọn "vỡ khi vận chuyển" → shop chịu ship. */
    @Test
    void verdictOverridesTheReasonTheCustomerPicked() throws Exception {
        One o = order(500_000, 1);
        long id = openRefund(o, "REFUND_ONLY", 1, "DAMAGED_IN_TRANSIT");
        seller(o.vendor(), id, "escalate", null).andExpect(status().isOk());
        admin(staffToken("HANDLE_DISPUTE"), "/disputes/" + id + "/resolve",
                "{\"outcome\":\"REFUND_NOW\",\"verdict\":\"Shop đóng gói sơ sài\"}").andExpect(status().isOk());
        assertThat(rr(id).get("at_fault_party")).isEqualTo("VENDOR");
        assertBooks(o, -30_000, 0, 30_000);
    }

    /** Món đầu lỗi hãng (shop giữ tiền), món cuối lỗi shop: ký quỹ còn lại phải được giải ngân, trừ ship. */
    @Test
    void mixedFaultsStillPayTheShopForTheCarrierPart() throws Exception {
        One o = order(200_000, 2);
        long first = openRefund(o, "REFUND_ONLY", 1, "DAMAGED_IN_TRANSIT");
        seller(o.vendor(), first, "escalate", null).andExpect(status().isOk());
        admin(staffToken("HANDLE_DISPUTE"), "/disputes/" + first + "/resolve",
                "{\"outcome\":\"CARRIER_FAULT\",\"verdict\":\"Vỡ do hãng\"}").andExpect(status().isOk());
        returnGoods(o, 1);
        assertThat(orderStatus(o.orderId())).isEqualTo("REFUNDED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("RELEASED");
        assertThat(wallet(o.vendor())).isEqualByComparingTo("130000");   // 200.000 − 10.000 − 60.000
        assertBooks(o, 130_000, 10_000, 60_000);
    }

    // ===== API báo trước số shop phải chịu =====

    @Test
    void shopSeesTheShippingItWillPayBeforeApproving() throws Exception {
        One o = order(100_000, 2);
        long part = openRefund(o, "RETURN_AND_REFUND", 1);
        sellerDetail(o, part).andExpect(jsonPath("$.data.at_fault_party").value("VENDOR"))
                .andExpect(jsonPath("$.data.shipping_charge.return_fee").value(SHIP))
                .andExpect(jsonPath("$.data.shipping_charge.outbound_fee").value(0))
                .andExpect(jsonPath("$.data.shipping_charge.estimated").value(true));
        seller(o.vendor(), part, "approve", "{\"resolution\":\"APPROVE_WITH_RETURN\"}").andExpect(status().isOk());
        goodsBack(o, part);
        long rest = openRefund(o, "RETURN_AND_REFUND", 1);
        sellerDetail(o, rest).andExpect(jsonPath("$.data.shipping_charge.total").value(2 * SHIP));
        sellerDetail(o, part).andExpect(jsonPath("$.data.shipping_charge.total").value(SHIP))
                .andExpect(jsonPath("$.data.shipping_charge.estimated").value(false));

        One broken = order(100_000, 1);
        sellerDetail(broken, openRefund(broken, "REFUND_ONLY", 1, "DAMAGED_IN_TRANSIT"))
                .andExpect(jsonPath("$.data.at_fault_party").value("CARRIER"))
                .andExpect(jsonPath("$.data.shipping_charge").doesNotExist());
    }

    private ResultActions sellerDetail(One o, long id) throws Exception {
        return mvc.perform(get("/api/v1/seller/refund-requests/" + id)
                .header(HttpHeaders.AUTHORIZATION, vendorAuth(o.vendor()))).andExpect(status().isOk());
    }

    @Test
    void walletShowsDebtAndReturnShippingRows() throws Exception {
        One paid = order(42_000, 1);
        release(paid);
        One returned = order("VNPAY", 500_000, 1, false, paid.vendor());
        returnGoods(returned, 1);
        mvc.perform(get("/api/v1/seller/wallet").header(HttpHeaders.AUTHORIZATION, vendorAuth(paid.vendor())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.outstanding_debt").value(20_100));
        One next = order("VNPAY", 100_000, 1, false, paid.vendor());
        release(next);
        mvc.perform(get("/api/v1/seller/wallet/transactions?type=RETURN_SHIPPING")
                        .param("month", java.time.YearMonth.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toString())   // created_at = giờ hệ thống
                        .header(HttpHeaders.AUTHORIZATION, vendorAuth(paid.vendor())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].net_amount").value(-20_100))
                .andExpect(jsonPath("$.data[0].state").value("DEDUCTED"))
                .andExpect(jsonPath("$.data[1].net_amount").value(-39_900));
    }

    // ===== Phần trả chỉ gồm Điểm =====

    @Test
    void coinsOnlyRefundClosesWithoutCallingTheGateway() throws Exception {
        One o = order(100_000, 2);
        long id = openRefund(o, "REFUND_ONLY", 1);
        // chụp lại như khi món này trả hoàn toàn bằng Điểm
        jdbc.update("UPDATE refund_requests SET refund_amount = 0, coin_refund_amount = refund_gross_amount WHERE id = ?", id);
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
        assertThat(paymentRefund(id)).isNull();
        assertThat(vnpayRefunds.calls()).isEmpty();
        assertThat(orderStatus(o.orderId())).isEqualTo("PARTIALLY_REFUNDED");
        assertLedgerBalanced("TRRF" + id);
    }
}
