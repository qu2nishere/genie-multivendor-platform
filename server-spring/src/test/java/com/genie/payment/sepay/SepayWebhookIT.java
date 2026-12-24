package com.genie.payment.sepay;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.order.reservation.application.ExpiredSessionSweeper;
import com.genie.payment.PaymentTestSupport;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** UC-PAY-03 nhánh VietQR — webhook SePay: Apikey, ghi sổ ngân hàng, khớp TR{id}, trùng id, lệch tiền, tiền trễ (plan C3 E06.07). */
class SepayWebhookIT extends PaymentTestSupport {

    private static final AtomicLong SEPAY_ID = new AtomicLong(System.nanoTime() % 1_000_000_000L * 10);

    @Autowired
    ExpiredSessionSweeper sweeper;

    static long nextId() {
        return SEPAY_ID.incrementAndGet();
    }

    ResultActions webhook(String key, long sepayId, String type, long amount, String content) throws Exception {
        String body = """
                {"id":%d,"gateway":"MBBank","transactionDate":"2026-06-08 14:25:00","accountNumber":"0001234567890",
                 "code":null,"content":%s,"transferType":"%s","transferAmount":%d,"accumulated":0,"subAccount":null,
                 "referenceCode":"FT%d","description":"BankAPINotify"}""".formatted(sepayId,
                content == null ? "null" : "\"" + content + "\"", type, amount, sepayId);
        var b = post("/api/v1/payments/sepay/webhook").contentType(MediaType.APPLICATION_JSON).content(body);
        if (key != null) {
            b.header(HttpHeaders.AUTHORIZATION, "Apikey " + key);
        }
        return mvc.perform(b);
    }

    Map<String, Object> bankRow(long sepayId) {
        return jdbc.queryForMap("SELECT status, matched_type, matched_id, note, transfer_type, amount, transaction_date "
                + "FROM bank_transactions WHERE sepay_id = ?", sepayId);
    }

    int bankRows(long sepayId) {
        return jdbc.queryForObject("SELECT count(*) FROM bank_transactions WHERE sepay_id = ?", Integer.class, sepayId);
    }

    int alerts() {
        return jdbc.queryForObject("SELECT count(*) FROM admin_notifications WHERE type = 'SYSTEM_ALERT'", Integer.class);
    }

    @Test
    void wrongOrMissingApiKeyIsRejectedAndNothingIsStored() throws Exception {
        long id = nextId();
        webhook("wrong-key", id, "in", 1000, "TR1").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
        webhook(null, id, "in", 1000, "TR1").andExpect(status().isUnauthorized());
        assertThat(bankRows(id)).isZero();
    }

    @Test
    void exactTransferPaysTheSessionPostsToBankAndReplayIsIgnored() throws Exception {
        Placed p = placeTwoShops("VIETQR");
        String code = latestCode(p.sessionId());
        long id = nextId();

        webhook("test-sepay-key", id, "in", p.amount(), "MBVCB.123." + code.toLowerCase() + " chuyen tien")
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));

        assertThat(txStatus(code)).isEqualTo("SUCCESS");
        assertThat(jdbc.queryForObject("SELECT gateway_transaction_id FROM payment_transactions WHERE id = ?", String.class,
                Long.parseLong(code.substring(2)))).isEqualTo("SEPAY:" + id);
        Map<String, Object> row = bankRow(id);
        assertThat(row.get("status")).isEqualTo("MATCHED");
        assertThat(row.get("matched_type")).isEqualTo("PAYMENT");
        assertThat(((Number) row.get("matched_id")).longValue()).isEqualTo(Long.parseLong(code.substring(2)));
        assertThat(row.get("transaction_date")).isNotNull();
        assertThat(jdbc.queryForList("SELECT status FROM orders WHERE checkout_session_id = ?", String.class, p.sessionId()))
                .containsOnly("PAID");
        assertThat(jdbc.queryForList("SELECT e.status || ':' || e.funding_source FROM escrow_ledgers e JOIN orders o ON "
                + "o.id = e.order_id WHERE o.checkout_session_id = ?", String.class, p.sessionId()))
                .containsOnly("HELD:ONLINE_GATEWAY");
        BigDecimal bank = jdbc.queryForObject("SELECT sum(l.debit) FROM financial_ledger l JOIN orders o ON o.id = l.order_id "
                + "WHERE o.checkout_session_id = ? AND l.account = 'BANK'", BigDecimal.class, p.sessionId());
        assertThat(bank).isEqualByComparingTo(BigDecimal.valueOf(p.amount()));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE channel = 'IN_APP' AND user_id = ? AND type = 'PAYMENT_SUCCESS'",
                Integer.class, p.buyer())).isEqualTo(1);

        // SePay gửi lại cùng id → 200, không thêm dòng, không ghi sổ thêm
        int ledger = jdbc.queryForObject("SELECT count(*) FROM financial_ledger", Integer.class);
        webhook("test-sepay-key", id, "in", p.amount(), code).andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        assertThat(bankRows(id)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM financial_ledger", Integer.class)).isEqualTo(ledger);

        // khách quét lại cùng mã và chuyển số khác (id khác) → lệnh hoàn đúng số vừa nhận, đơn và lần trả đầu giữ nguyên
        long again = nextId();
        int before = alerts();
        webhook("test-sepay-key", again, "in", p.amount() + 5_000, code).andExpect(status().isOk());
        assertThat(bankRow(again).get("status")).isEqualTo("MATCHED");
        assertThat(bankRow(again).get("note")).isEqualTo("DUPLICATE_PAYMENT_REFUND");
        assertThat(alerts()).isEqualTo(before + 1);
        long extra = ((Number) bankRow(again).get("matched_id")).longValue();
        assertThat("TR" + extra).isNotEqualTo(code);
        assertThat(refundOf(extra)).isEqualTo("DUPLICATE_PAYMENT:PENDING:MANUAL_TRANSFER:" + (p.amount() + 5_000));
        assertThat(txStatus(code)).isEqualTo("SUCCESS");
        assertThat(jdbc.queryForObject("SELECT sum(credit) - sum(debit) FROM financial_ledger WHERE reference_id = ? AND "
                + "account = 'CUSTOMER_REFUND_PAYABLE'", BigDecimal.class, "TR" + extra))
                .isEqualByComparingTo(BigDecimal.valueOf(p.amount() + 5_000));

        // SePay gửi lại lần chuyển thứ hai → không mở thêm lệnh
        webhook("test-sepay-key", again, "in", p.amount() + 5_000, code).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM payment_transactions WHERE checkout_session_id = ?",
                Integer.class, p.sessionId())).isEqualTo(2);
        // trang thanh toán vẫn báo theo lần trả đầu
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/me/checkout-sessions/" + p.sessionId())
                        .header(org.springframework.http.HttpHeaders.AUTHORIZATION, auth(p.buyer())))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.payment.status").value("SUCCESS"));
    }

    @Test
    void transferToACodeReplacedByAnotherMethodIsRefundedAndTheSessionKeepsWaiting() throws Exception {
        Placed p = placeOneShop("VIETQR", 120_000);
        String old = latestCode(p.sessionId());
        mvc.perform(post("/api/v1/me/checkout-sessions/" + p.sessionId() + "/payments")
                .header(org.springframework.http.HttpHeaders.AUTHORIZATION, auth(p.buyer()))
                .header("Idempotency-Key", com.genie.support.OrderTestData.key()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"payment_method\":\"VNPAY\",\"return_url\":\"http://localhost:4321/checkout/result\"}"))
                .andExpect(status().isOk());
        long id = nextId();

        webhook("test-sepay-key", id, "in", p.amount(), old).andExpect(status().isOk());

        assertThat(bankRow(id).get("note")).isEqualTo("LATE_PAYMENT_REFUND");
        assertThat(refundOf(((Number) bankRow(id).get("matched_id")).longValue()))
                .isEqualTo("LATE_PAYMENT:PENDING:MANUAL_TRANSFER:" + p.amount());
        assertThat(txStatus(old)).isEqualTo("CANCELLED");
        assertThat(jdbc.queryForObject("SELECT status FROM checkout_sessions WHERE id = ?", String.class, p.sessionId()))
                .isEqualTo("PAYMENT_PENDING");
    }

    private String refundOf(long txId) {
        return jdbc.queryForObject("SELECT purpose || ':' || status || ':' || method || ':' || amount::bigint FROM payment_refunds "
                + "WHERE source_payment_transaction_id = ?", String.class, txId);
    }

    @Test
    void wrongAmountStaysUnmatchedAndAlertsStaff() throws Exception {
        Placed p = placeOneShop("VIETQR", 150_000);
        String code = latestCode(p.sessionId());
        long id = nextId();
        int before = alerts();

        webhook("test-sepay-key", id, "in", p.amount() - 1000, code).andExpect(status().isOk());

        assertThat(txStatus(code)).isEqualTo("PENDING");
        assertThat(bankRow(id).get("status")).isEqualTo("UNMATCHED");
        assertThat((String) bankRow(id).get("note")).startsWith("AMOUNT_MISMATCH");
        assertThat(alerts()).isEqualTo(before + 1);
        assertThat(jdbc.queryForObject("SELECT status FROM checkout_sessions WHERE id = ?", String.class, p.sessionId()))
                .isEqualTo("PAYMENT_PENDING");
    }

    @Test
    void transfersWithoutAKnownCodeAreLoggedButNotMatched() throws Exception {
        int before = alerts();
        long noCode = nextId();
        webhook("test-sepay-key", noCode, "in", 50_000, "chuyen tien an trua").andExpect(status().isOk());
        assertThat(bankRow(noCode).get("status")).isEqualTo("UNMATCHED");
        assertThat(bankRow(noCode).get("note")).isEqualTo("NO_CODE");

        long fee = nextId();
        webhook("test-sepay-key", fee, "out", 11_000, "Phi duy tri tai khoan").andExpect(status().isOk());
        assertThat(bankRow(fee).get("status")).isEqualTo("IGNORED");
        assertThat(bankRow(fee).get("transfer_type")).isEqualTo("OUT");

        long refund = nextId();   // chưa có bộ khớp hoàn tiền (C8)
        webhook("test-sepay-key", refund, "in", 10_000, "TRRF15").andExpect(status().isOk());
        assertThat(bankRow(refund).get("note")).isEqualTo("NO_MATCHER_FOR_TRRF");

        long unknown = nextId();
        webhook("test-sepay-key", unknown, "in", 10_000, "TR999999999").andExpect(status().isOk());
        assertThat(bankRow(unknown).get("note")).isEqualTo("PAYMENT_NOT_FOUND");
        assertThat(alerts()).isEqualTo(before + 3);   // tiền ra không mang mã → không báo
    }

    @Test
    void transferToAVnpayPaymentCodeIsNotMatched() throws Exception {
        Placed p = placeOneShop("VNPAY", 60_000);
        String code = latestCode(p.sessionId());
        long id = nextId();
        webhook("test-sepay-key", id, "in", p.amount(), code).andExpect(status().isOk());
        assertThat(bankRow(id).get("note")).isEqualTo("NOT_VIETQR_PAYMENT");
        assertThat(txStatus(code)).isEqualTo("PENDING");
    }

    @Test
    void lateTransferAfterAutoCancelIsBookedAsCustomerRefund() throws Exception {
        Placed p = placeOneShop("VIETQR", 110_000);
        String code = latestCode(p.sessionId());
        clock.advance(Duration.ofMinutes(16));
        sweeper.run();
        assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE checkout_session_id = ?", String.class,
                p.sessionId())).isEqualTo("AUTO_CANCELLED");
        int before = alerts();
        long id = nextId();

        webhook("test-sepay-key", id, "in", p.amount(), code).andExpect(status().isOk());

        assertThat(txStatus(code)).isEqualTo("SUCCESS");
        assertThat(bankRow(id).get("status")).isEqualTo("MATCHED");
        assertThat(bankRow(id).get("note")).isEqualTo("LATE_PAYMENT_REFUND");
        assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE checkout_session_id = ?", String.class,
                p.sessionId())).isEqualTo("AUTO_CANCELLED");
        assertThat(jdbc.queryForObject("SELECT debit FROM financial_ledger WHERE reference_id = ? AND account = 'BANK'",
                BigDecimal.class, code)).isEqualByComparingTo(BigDecimal.valueOf(p.amount()));
        assertThat(jdbc.queryForObject("SELECT credit FROM financial_ledger WHERE reference_id = ? AND account = "
                + "'CUSTOMER_REFUND_PAYABLE'", BigDecimal.class, code)).isEqualByComparingTo(BigDecimal.valueOf(p.amount()));
        assertThat(alerts()).isEqualTo(before + 1);
        assertThat(data.reserved(p.a().variantId())).isZero();
    }

    @Test
    void parallelDeliveriesPayExactlyOnce() throws Exception {
        Placed p = placeOneShop("VIETQR", 130_000);
        String code = latestCode(p.sessionId());
        long same = nextId();
        long o1 = nextId();
        long o2 = nextId();
        var pool = java.util.concurrent.Executors.newFixedThreadPool(6);
        var start = new java.util.concurrent.CountDownLatch(1);
        var jobs = new java.util.ArrayList<java.util.concurrent.Future<Integer>>();
        for (int i = 0; i < 6; i++) {
            long id = i < 4 ? same : i == 4 ? o1 : o2;   // 4 lần gửi lại cùng id + 2 lần chuyển khác id
            jobs.add(pool.submit(() -> {
                start.await();
                return webhook("test-sepay-key", id, "in", p.amount(), code).andReturn().getResponse().getStatus();
            }));
        }
        start.countDown();
        for (var j : jobs) {
            assertThat(j.get()).isEqualTo(200);
        }
        pool.shutdown();

        assertThat(txStatus(code)).isEqualTo("SUCCESS");
        assertThat(bankRows(same)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM bank_transactions WHERE matched_type = 'PAYMENT' AND "
                + "matched_id = ?", Integer.class, Long.parseLong(code.substring(2)))).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM escrow_ledgers e JOIN orders o ON o.id = e.order_id WHERE "
                + "o.checkout_session_id = ?", Integer.class, p.sessionId())).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM financial_ledger l JOIN orders o ON o.id = l.order_id WHERE "
                + "o.checkout_session_id = ? AND l.account = 'BANK'", Integer.class, p.sessionId())).isEqualTo(1);
        assertThat(data.stock(p.a().variantId())).isEqualTo(9);
    }

    @Test
    void devSimulatorGoesThroughTheRealWebhookPath() throws Exception {
        Placed p = placeOneShop("VIETQR", 95_000);
        String code = latestCode(p.sessionId());

        mvc.perform(post("/api/v1/dev/payments/sepay/transfers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"" + code + "\",\"amount\":" + p.amount() + "}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("MATCHED"));
        assertThat(txStatus(code)).isEqualTo("SUCCESS");
    }
}
