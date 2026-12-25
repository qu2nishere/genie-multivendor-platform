package com.genie.payment.vnpay;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.payment.PaymentTestSupport;
import com.genie.support.OrderTestData;
import java.time.Duration;
import java.util.Map;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** UC-PAY-01 luồng thay thế — thanh toán lại / đổi phương thức (API 6.12; plan C3 D6, E05.08) + trang giả lập VNPay. */
class CheckoutRetryPaymentIT extends PaymentTestSupport {

    private ResultActions repay(long user, long session, String method, String key) throws Exception {
        var req = post("/api/v1/me/checkout-sessions/" + session + "/payments").header(HttpHeaders.AUTHORIZATION, auth(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"payment_method\":\"" + method + "\",\"return_url\":\"http://localhost:4321/checkout/result\"}");
        if (key != null) {
            req.header("Idempotency-Key", key);
        }
        return mvc.perform(req);
    }

    @Test
    void failedThenRetryCreatesANewTransactionThatCanSucceed() throws Exception {
        Placed p = placeOneShop("VNPAY", 150_000);
        String first = latestCode(p.sessionId());
        ipn(vnpayCallback(first, p.amount(), false)).andExpect(jsonPath("$.RspCode").value("00"));

        repay(p.buyer(), p.sessionId(), "VNPAY", OrderTestData.key()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.payment.status").value("PENDING"))
                .andExpect(jsonPath("$.data.payment.payment_url").value(Matchers.containsString("vnp_TxnRef=TR")));
        String second = latestCode(p.sessionId());
        assertThat(second).isNotEqualTo(first);
        assertThat(txStatus(first)).isEqualTo("FAILED");

        ipn(vnpayCallback(second, p.amount(), true)).andExpect(jsonPath("$.RspCode").value("00"));
        assertThat(jdbc.queryForObject("SELECT status FROM checkout_sessions WHERE id = ?", String.class, p.sessionId()))
                .isEqualTo("COMPLETED");
        // phiên đã xong → thanh toán lại bị chặn
        repay(p.buyer(), p.sessionId(), "VIETQR", OrderTestData.key()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GNE-PAY-4094"));
    }

    /** VNPay từ chối mở lại một mã đã dùng, nên khách đóng trang VNPay rồi bấm trả lại phải nhận mã mới (chạy thật 2026-12-24). */
    @Test
    void retryingWithVnpayUsesANewCodeEvenWhenTheFirstIsStillPending() throws Exception {
        Placed p = placeOneShop("VNPAY", 130_000);
        String first = latestCode(p.sessionId());
        String key = OrderTestData.key();

        repay(p.buyer(), p.sessionId(), "VNPAY", key).andExpect(status().isOk());
        String second = latestCode(p.sessionId());
        assertThat(second).isNotEqualTo(first);
        assertThat(txStatus(first)).isEqualTo("CANCELLED");
        // gửi lại cùng khóa (mạng chập chờn) → vẫn mã đó
        repay(p.buyer(), p.sessionId(), "VNPAY", key).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.payment.payment_url").value(Matchers.containsString("vnp_TxnRef=" + second)));
        assertThat(latestCode(p.sessionId())).isEqualTo(second);
    }

    /** Khách trả xong ở trang đầu, tin báo tới chậm nên đã bấm trả lại: tiền vẫn tính cho đơn, không bắt trả lần nữa. */
    @Test
    void paymentOnTheFirstVnpayPageStillPaysTheOrder() throws Exception {
        Placed p = placeOneShop("VNPAY", 140_000);
        String first = latestCode(p.sessionId());
        repay(p.buyer(), p.sessionId(), "VNPAY", OrderTestData.key()).andExpect(status().isOk());
        String second = latestCode(p.sessionId());

        ipn(vnpayCallback(first, p.amount(), true)).andExpect(jsonPath("$.RspCode").value("00"));
        assertThat(txStatus(first)).isEqualTo("SUCCESS");
        assertThat(txStatus(second)).isEqualTo("CANCELLED");
        assertThat(jdbc.queryForObject("SELECT status FROM checkout_sessions WHERE id = ?", String.class, p.sessionId()))
                .isEqualTo("COMPLETED");

        // trả luôn cả trang thứ hai → khoản trùng, tự hoàn
        ipn(vnpayCallback(second, p.amount(), true)).andExpect(jsonPath("$.RspCode").value("00"));
        assertThat(jdbc.queryForList("SELECT purpose || ':' || status FROM payment_refunds WHERE "
                + "source_payment_transaction_id = ?", String.class, Long.parseLong(second.substring(2))))
                .containsExactly("DUPLICATE_PAYMENT:SUCCESS");
    }

    @Test
    void switchingMethodCancelsThePendingTransaction() throws Exception {
        Placed p = placeOneShop("VNPAY", 60_000);
        String first = latestCode(p.sessionId());

        repay(p.buyer(), p.sessionId(), "VIETQR", OrderTestData.key()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.payment.method").value("VIETQR"))
                .andExpect(jsonPath("$.data.payment.vietqr.transfer_content").value(Matchers.startsWith("TR")))
                .andExpect(jsonPath("$.data.payment.vietqr.qr_payload").value(Matchers.startsWith("GENIE-DEMO-TR")))
                .andExpect(jsonPath("$.data.payment.vietqr.qr_image_url").doesNotExist())
                .andExpect(jsonPath("$.data.payment.vietqr.simulated").value(true));
        assertThat(txStatus(first)).isEqualTo("CANCELLED");
        assertThat(jdbc.queryForObject("SELECT payment_method FROM orders WHERE checkout_session_id = ?", String.class,
                p.sessionId())).isEqualTo("VIETQR");
        // khách vẫn trả ở trang VNPay cũ → ghi nhận, tự hoàn về VNPay, không chốt đơn; IPN gửi lại → 02
        ipn(vnpayCallback(first, p.amount(), true)).andExpect(jsonPath("$.RspCode").value("00"));
        ipn(vnpayCallback(first, p.amount(), true)).andExpect(jsonPath("$.RspCode").value("02"));
        assertThat(txStatus(first)).isEqualTo("REFUNDED");
        assertThat(jdbc.queryForList("SELECT purpose || ':' || status FROM payment_refunds WHERE "
                + "source_payment_transaction_id = ?", String.class, Long.parseLong(first.substring(2))))
                .containsExactly("LATE_PAYMENT:SUCCESS");
        assertThat(jdbc.queryForObject("SELECT status FROM checkout_sessions WHERE id = ?", String.class, p.sessionId()))
                .isEqualTo("PAYMENT_PENDING");
    }

    @Test
    void switchingToCodCompletesTheSessionAndOpensCodEscrow() throws Exception {
        Placed p = placeOneShop("VNPAY", 110_000);
        String first = latestCode(p.sessionId());

        repay(p.buyer(), p.sessionId(), "COD", OrderTestData.key()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.payment.method").value("COD"));
        assertThat(txStatus(first)).isEqualTo("CANCELLED");
        assertThat(data.stock(p.a().variantId())).isEqualTo(9);
        assertThat(data.reserved(p.a().variantId())).isZero();
        assertThat(jdbc.queryForObject("SELECT e.status FROM escrow_ledgers e JOIN orders o ON o.id = e.order_id WHERE "
                + "o.checkout_session_id = ?", String.class, p.sessionId())).isEqualTo("PENDING_FUNDING");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE channel = 'IN_APP' AND user_id = ? AND type = 'NEW_ORDER_FOR_VENDOR'",
                Integer.class, p.a().vendorUserId())).isEqualTo(1);
    }

    @Test
    void retryIsGuardedByOwnershipExpiryAndIdempotencyKey() throws Exception {
        Placed p = placeOneShop("VNPAY", 50_000);
        repay(buyer(), p.sessionId(), "VNPAY", OrderTestData.key()).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("GNE-PAY-4041"));
        repay(p.buyer(), p.sessionId(), "VNPAY", null).andExpect(status().isUnprocessableEntity());
        clock.advance(Duration.ofMinutes(16));
        repay(p.buyer(), p.sessionId(), "VNPAY", OrderTestData.key()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GNE-INV-4093"));
    }

    @Test
    void devGatewayPageRunsTheRealIpnAndReturnFlow() throws Exception {
        Placed p = placeOneShop("VNPAY", 95_000);
        String url = json(mvc.perform(get("/api/v1/me/checkout-sessions/" + p.sessionId())
                .header(HttpHeaders.AUTHORIZATION, auth(p.buyer()))).andReturn(), "$.data.payment.payment_url");
        Map<String, String> query = decodeQuery(url);

        String html = mvc.perform(withParams(get("/api/v1/dev/payments/vnpay/pay"), query)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(html).contains("id=\"pay-success\"").contains(latestCode(p.sessionId()));

        mvc.perform(post("/api/v1/dev/payments/vnpay/complete").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("txn_ref", latestCode(p.sessionId())).param("amount", String.valueOf(p.amount()))
                        .param("order_info", "Thanh toan").param("result", "success"))
                .andExpect(status().isFound())
                .andExpect(header().string(HttpHeaders.LOCATION, Matchers.startsWith(
                        "http://localhost:8080/api/v1/payments/vnpay/return?vnp_Amount=")));
        assertThat(jdbc.queryForObject("SELECT status FROM checkout_sessions WHERE id = ?", String.class, p.sessionId()))
                .isEqualTo("COMPLETED");

        // chữ ký sai ở trang giả lập → 400
        query.put("vnp_SecureHash", "0".repeat(128));
        mvc.perform(withParams(get("/api/v1/dev/payments/vnpay/pay"), query)).andExpect(status().isBadRequest());
    }

    /** Tách query string như servlet container ({@code +} = khoảng trắng, giải mã %XX). */
    private static Map<String, String> decodeQuery(String url) {
        Map<String, String> m = new java.util.LinkedHashMap<>();
        for (String pair : url.substring(url.indexOf('?') + 1).split("&")) {
            int i = pair.indexOf('=');
            m.put(java.net.URLDecoder.decode(pair.substring(0, i), java.nio.charset.StandardCharsets.UTF_8),
                    java.net.URLDecoder.decode(pair.substring(i + 1), java.nio.charset.StandardCharsets.UTF_8));
        }
        return m;
    }
}
