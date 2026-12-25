package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.order.reservation.application.ExpiredSessionSweeper;
import com.genie.payment.refund.application.VnpayRefundSyncJob;
import com.genie.support.OrderTestData;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/** Lệnh hoàn cho khoản khách trả trùng / trả trễ (policy 9.4; plan sửa sổ cái L05.07). */
class DuplicatePaymentRefundIT extends RefundTestSupport {

    @Autowired
    ExpiredSessionSweeper sweeper;

    @Autowired
    VnpayRefundSyncJob vnpaySync;

    record Session(long buyer, long sessionId, long total, long vendor, long variant) {
    }

    Session place(String method, long price) throws Exception {
        long u = buyer();
        long addr = data.address(u, 79, "26740", true);
        long shop = data.shop();
        data.pickup(shop, 79, "26740");
        OrderTestData.Sku sku = data.sku(shop, price, 50);
        long line = addLine(u, sku.variantId(), 1);
        var r = place(u, addr, method, line).andExpect(status().isCreated()).andReturn();
        return new Session(u, Long.parseLong(json(r, "$.data.id")), Long.parseLong(json(r, "$.data.summary.grand_total")),
                shop, sku.variantId());
    }

    /** Một lần thử thanh toán nữa cho phiên (như khách mở hai tab VNPay) — id lớn hơn lần đầu. */
    long anotherAttempt(Session s, String method) {
        return jdbc.queryForObject("""
                INSERT INTO payment_transactions (checkout_session_id, idempotency_key, amount, refunded_amount, payment_method,
                                                  status, version, created_at)
                VALUES (?, ?, ?, 0, ?, 'PENDING', 0, now()) RETURNING id""", Long.class, s.sessionId(),
                "test-attempt-" + System.nanoTime(), s.total(), method);
    }

    Map<String, Object> refundOf(long txId) {
        return jdbc.queryForMap("SELECT * FROM payment_refunds WHERE source_payment_transaction_id = ?", txId);
    }

    long owed(long txId) {
        return jdbc.queryForObject("SELECT coalesce(sum(credit - debit), 0) FROM financial_ledger "
                + "WHERE account = 'CUSTOMER_REFUND_PAYABLE' AND reference_id IN (?, ?)", BigDecimal.class,
                "TR" + txId, "TRDP" + refundOf(txId).get("id")).longValue();
    }

    @Test
    void vnpayDuplicateIsRefundedAndTheRealOrderStillRefundsAgainstTheFundingTransaction() throws Exception {
        Session s = place("VNPAY", 180_000);
        long first = Long.parseLong(latestCode(s.sessionId()).substring(2));
        long second = anotherAttempt(s, "VNPAY");
        ipn(vnpayCallback("TR" + second, s.total(), true));        // lần thứ hai trả trước → nạp ký quỹ
        ipn(vnpayCallback("TR" + first, s.total(), true));         // lần đầu tới sau → trả trùng
        ipn(vnpayCallback("TR" + first, s.total(), true));         // IPN gửi lại

        Map<String, Object> dup = refundOf(first);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM payment_refunds WHERE source_payment_transaction_id = ?",
                Integer.class, first)).isEqualTo(1);
        assertThat(dup.get("purpose")).isEqualTo("DUPLICATE_PAYMENT");
        assertThat(dup.get("method")).isEqualTo("VNPAY_API");
        assertThat(dup.get("refund_request_id")).isNull();
        assertThat(dup.get("status")).isEqualTo("SUCCESS");          // gọi cổng ngay sau commit
        assertThat(owed(first)).isZero();                            // CUSTOMER_REFUND_PAYABLE về 0
        assertThat(ledger("TRDP" + dup.get("id"), "GATEWAY_CLEARING", true)).isEqualTo(s.total());
        assertLedgerBalanced("TRDP" + dup.get("id"));

        // hoàn đơn thật trong phiên có trả trùng → lấy giao dịch đã nạp ký quỹ (L05.05)
        long orderId = jdbc.queryForObject("SELECT id FROM orders WHERE checkout_session_id = ?", Long.class, s.sessionId());
        shipment(orderId, now().minusDays(2));
        delivered(orderId, now().minusDays(1));
        One o = new One(orderId, s.buyer(), s.vendor(), s.variant(), s.sessionId());
        long rr = openRefund(o, "REFUND_ONLY", 1);
        seller(o.vendor(), rr, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
        assertThat(((Number) paymentRefund(rr).get("payment_transaction_id")).longValue()).isEqualTo(second);
        assertThat(rrStatus(rr)).isEqualTo("REFUNDED");
    }

    @Test
    void vietqrLatePaymentWaitsForTheBuyerAccountThenMatchesTheTransfer() throws Exception {
        Session s = place("VIETQR", 90_000);
        String code = latestCode(s.sessionId());
        clock.advance(Duration.ofMinutes(16));
        sweeper.run();
        sepay("in", s.total(), code).andExpect(status().isOk());   // tiền về sau khi đơn đã tự hủy
        long tx = Long.parseLong(code.substring(2));
        Map<String, Object> late = refundOf(tx);
        long id = ((Number) late.get("id")).longValue();
        assertThat(late.get("purpose")).isEqualTo("LATE_PAYMENT");
        assertThat(late.get("method")).isEqualTo("MANUAL_TRANSFER");

        mvc.perform(get("/api/v1/me/payment-refunds").header(HttpHeaders.AUTHORIZATION, auth(s.buyer())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].needs_account").value(true))
                .andExpect(jsonPath("$.data[0].code").value("TRDP" + id));
        String account = "{\"bank_code\":\"VCB\",\"account_number\":\"0071000006712\",\"account_holder\":\"tran thi mai\"}";
        mvc.perform(put("/api/v1/me/payment-refunds/" + id + "/payout-account").header(HttpHeaders.AUTHORIZATION, auth(buyer()))
                .contentType(MediaType.APPLICATION_JSON).content(account)).andExpect(status().isNotFound());   // người khác
        mvc.perform(put("/api/v1/me/payment-refunds/" + id + "/payout-account")
                        .header(HttpHeaders.AUTHORIZATION, auth(s.buyer())).contentType(MediaType.APPLICATION_JSON)
                        .content(account))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.account_masked").value("Vietcombank ••6712"))
                .andExpect(jsonPath("$.data.needs_account").value(false));
        String staff = staffToken("HANDLE_DISPUTE");
        adminGet(staff, "/payment-refunds?purpose=LATE_PAYMENT").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == " + id + ")].account.account_number").value("0071000006712"));

        sepay("out", s.total() - 1_000, "MB chuyen tien TRDP" + id).andExpect(status().isOk());
        assertThat(paymentRefund(id, "status")).isEqualTo("PENDING");   // lệch tiền
        sepay("out", s.total(), "MB chuyen tien TRDP" + id).andExpect(status().isOk());
        assertThat(paymentRefund(id, "status")).isEqualTo("SUCCESS");
        assertThat(owed(tx)).isZero();
        assertThat(ledger("TRDP" + id, "BANK", true)).isEqualTo(s.total());
    }

    @Test
    void legacyOwedPaymentsGetAManualRefundOrderThatOnlyRunsWhenStaffClick() throws Exception {
        Session s = place("VNPAY", 95_000);
        long first = Long.parseLong(latestCode(s.sessionId()).substring(2));
        long second = anotherAttempt(s, "VNPAY");
        ipn(vnpayCallback("TR" + second, s.total(), true));
        vnpayRefunds.willReturn(com.genie.payment.vnpay.application.VnpayRefundGateway.Outcome.pending("94", "chờ"));
        ipn(vnpayCallback("TR" + first, s.total(), true));
        // dựng lại dữ liệu trước V44: có nợ phải hoàn nhưng chưa có lệnh
        jdbc.update("DELETE FROM payment_refunds WHERE source_payment_transaction_id = ?", first);
        jdbc.update(v44BackfillStatement());
        Map<String, Object> legacy = refundOf(first);
        assertThat(legacy.get("auto_execute")).isEqualTo(false);
        assertThat(legacy.get("purpose")).isEqualTo("DUPLICATE_PAYMENT");

        vnpayRefunds.reset();
        vnpaySync.run(Duration.ZERO);   // không tự chạy — có thể đã hoàn tay ngoài hệ thống
        assertThat(refundOf(first).get("status")).isEqualTo("PENDING");
        assertThat(vnpayRefunds.calls()).isEmpty();

        long id = ((Number) legacy.get("id")).longValue();
        mvc.perform(post("/api/v1/admin/payment-refunds/" + id + "/execute")
                        .header(HttpHeaders.AUTHORIZATION, staffToken("PROCESS_PAYOUT")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("SUCCESS"));
        assertThat(owed(first)).isZero();
    }

    String paymentRefund(long id, String column) {
        return jdbc.queryForObject("SELECT " + column + " FROM payment_refunds WHERE id = ?", String.class, id);
    }

    static String v44BackfillStatement() throws Exception {
        String sql = Files.readString(Path.of("src/main/resources/db/migration/V44__payment_refund_purpose.sql"),
                StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("(INSERT INTO payment_refunds .*?);", Pattern.DOTALL).matcher(sql);
        assertThat(m.find()).isTrue();
        return m.group(1);
    }
}
