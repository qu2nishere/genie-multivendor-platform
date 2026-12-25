package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.payment.refund.application.VnpayRefundSyncJob;
import com.genie.payment.sepay.application.BankRematchService;
import com.genie.payment.sepay.application.SepayWebhookService;
import com.genie.payment.vnpay.application.VnpayRefundGateway;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;

/** Tự khớp lại giao dịch ngân hàng lỗi và đồng bộ lệnh hoàn VNPay còn chờ (plan sửa sổ cái L02.07). */
class BankRematchIT extends RefundTestSupport {

    @Autowired
    BankRematchService rematch;

    @Autowired
    SepayWebhookService webhook;

    @Autowired
    VnpayRefundSyncJob vnpaySync;

    long amount(long rrId) {
        return ((BigDecimal) rr(rrId).get("refund_amount")).longValue();
    }

    Map<String, Object> bankRow(long rrId) {
        return jdbc.queryForMap("SELECT * FROM bank_transactions WHERE content LIKE ? ORDER BY id DESC LIMIT 1",
                "%TRRF" + rrId);
    }

    long bankId(long rrId) {
        return ((Number) bankRow(rrId).get("id")).longValue();
    }

    int alerts(String titlePart) {
        return jdbc.queryForObject("SELECT count(*) FROM admin_notifications WHERE title LIKE ?", Integer.class,
                "%" + titlePart + "%");
    }

    /** Lệnh chuyển khoản hoàn đang chờ; SePay báo tiền ra khi ký quỹ bị ép RELEASED → ghi nhận lỗi thật. */
    long failedOutgoingRefund(One o) throws Exception {
        long id = openRefund(o, "REFUND_ONLY", 1);
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
        jdbc.update("UPDATE escrow_ledgers SET status = 'RELEASED' WHERE order_id = ?", o.orderId());
        sepay("out", amount(id), "MB chuyen tien TRRF" + id).andExpect(status().isOk());
        return id;
    }

    @Test
    void temporaryFailureIsAlertedThenRematchedByTheJob() throws Exception {
        One o = deliveredOrder("VIETQR", 150_000, 1);
        int before = alerts("Ghi nhận giao dịch ngân hàng bị lỗi");
        long id = failedOutgoingRefund(o);
        assertThat(bankRow(id).get("status")).isEqualTo("UNMATCHED");
        assertThat((String) bankRow(id).get("note")).startsWith("ERROR: IllegalStateException #1");
        assertThat(paymentRefund(id).get("status")).isEqualTo("PENDING");
        // báo nhân viên, dặn không chuyển lại (L02.01) — thông báo ghi sau commit
        assertThat(alerts("Ghi nhận giao dịch ngân hàng bị lỗi")).isEqualTo(before + 1);
        assertThat(jdbc.queryForObject("SELECT content FROM admin_notifications WHERE title LIKE ? ORDER BY id DESC LIMIT 1",
                String.class, "%SePay #%")).contains("KHÔNG chuyển lại");

        rematch.run();   // vẫn lỗi → đếm lần
        assertThat((String) bankRow(id).get("note")).startsWith("ERROR: IllegalStateException #2");

        jdbc.update("UPDATE escrow_ledgers SET status = 'DISPUTED' WHERE order_id = ?", o.orderId());   // hết lỗi tạm
        assertThat(rematch.run()).isPositive();
        assertThat(bankRow(id).get("status")).isEqualTo("MATCHED");
        assertThat(paymentRefund(id).get("status")).isEqualTo("SUCCESS");
        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
        assertThat(ledger("TRRF" + id, "BANK", true)).isEqualTo(amount(id));
        assertLedgerBalanced("TRRF" + id);

        rematch.run();   // đã khớp: không ghi lần hai
        assertThat(ledger("TRRF" + id, "BANK", true)).isEqualTo(amount(id));
    }

    @Test
    void jobGivesUpAfterFiveRetries() throws Exception {
        One o = deliveredOrder("VIETQR", 151_000, 1);
        long id = failedOutgoingRefund(o);
        for (int i = 0; i < SepayWebhookService.MAX_RETRIES + 2; i++) {
            rematch.run();
        }
        assertThat((String) bankRow(id).get("note")).endsWith("#" + (SepayWebhookService.MAX_RETRIES + 1));
        assertThat(alerts("Đã thử khớp lại")).isPositive();
    }

    @Test
    void twoConcurrentRematchesBookOnlyOnce() throws Exception {
        One o = deliveredOrder("VIETQR", 152_000, 1);
        long id = failedOutgoingRefund(o);
        jdbc.update("UPDATE escrow_ledgers SET status = 'DISPUTED' WHERE order_id = ?", o.orderId());
        long bank = bankId(id);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<String> call = () -> {
                start.await();
                return webhook.rematch(bank).status();
            };
            var a = pool.submit(call);
            var b = pool.submit(call);
            start.countDown();
            assertThat(a.get()).isEqualTo("MATCHED");
            assertThat(b.get()).isEqualTo("MATCHED");
        } finally {
            pool.shutdownNow();
        }
        assertThat(ledger("TRRF" + id, "BANK", true)).isEqualTo(amount(id));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM system_logs WHERE action_type = 'REFUND_PROCESSED' "
                + "AND reference_id = ?", Integer.class, String.valueOf(id))).isEqualTo(1);
    }

    @Test
    void amountMismatchIsNotRetriedAutomaticallyButStaffCanRematch() throws Exception {
        String finance = staffToken("PROCESS_PAYOUT");
        One o = deliveredOrder("VIETQR", 153_000, 1);
        long id = openRefund(o, "REFUND_ONLY", 1);
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
        sepay("out", amount(id) - 1_000, "MB chuyen tien TRRF" + id).andExpect(status().isOk());
        assertThat((String) bankRow(id).get("note")).startsWith("AMOUNT_MISMATCH");
        rematch.run();
        assertThat(bankRow(id).get("status")).isEqualTo("UNMATCHED");
        assertThat(paymentRefund(id).get("status")).isEqualTo("PENDING");

        adminGet(finance, "/bank-transactions?status=UNMATCHED&type=OUT").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == " + bankId(id) + ")].reason").value("AMOUNT_MISMATCH"));
        mvc.perform(post("/api/v1/admin/bank-transactions/" + bankId(id) + "/rematch")
                        .header(HttpHeaders.AUTHORIZATION, finance))
                .andExpect(status().isUnprocessableEntity());   // thiếu Idempotency-Key → 422 GNE-VAL-4220
        mvc.perform(post("/api/v1/admin/bank-transactions/" + bankId(id) + "/rematch")
                        .header(HttpHeaders.AUTHORIZATION, finance).header("Idempotency-Key", "k-" + id))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("UNMATCHED"));
        mvc.perform(post("/api/v1/admin/bank-transactions/" + bankId(id) + "/rematch")
                        .header(HttpHeaders.AUTHORIZATION, staffToken("VIEW_FINANCE")).header("Idempotency-Key", "x"))
                .andExpect(status().isForbidden());
    }

    @Test
    void unfreezeRematchesTheOrderRefundRightAway() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VIETQR", 154_000, 1);
        long id = failedOutgoingRefund(o);
        jdbc.update("UPDATE escrow_ledgers SET status = 'FROZEN', status_before_freeze = 'DISPUTED' WHERE order_id = ?",
                o.orderId());
        long escrow = ((Number) escrow(o.orderId()).get("id")).longValue();
        admin(staff, "/escrows/" + escrow + "/unfreeze", null).andExpect(status().isOk());
        assertThat(bankRow(id).get("status")).isEqualTo("MATCHED");
        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("REFUNDED");
    }

    @Test
    void vnpaySyncJobBooksARefundTheGatewayAlreadyMadeExactlyOnce() throws Exception {
        One o = deliveredOrder("VNPAY", 155_000, 1);
        long id = openRefund(o, "REFUND_ONLY", 1);
        vnpayRefunds.willReturn(VnpayRefundGateway.Outcome.pending("94", "đang xử lý"));
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
        assertThat(paymentRefund(id).get("status")).isEqualTo("PENDING");
        assertThat(((Number) paymentRefund(id).get("attempts")).intValue()).isEqualTo(1);

        vnpaySync.run(Duration.ZERO);   // cổng vẫn đang xử lý
        assertThat(paymentRefund(id).get("status")).isEqualTo("PENDING");

        vnpayRefunds.queryReturns(VnpayRefundGateway.Outcome.success("VNP-RF-" + id));
        vnpaySync.run(Duration.ZERO);
        assertThat(paymentRefund(id).get("status")).isEqualTo("SUCCESS");
        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
        vnpaySync.run(Duration.ZERO);
        assertThat(ledger("TRRF" + id, "GATEWAY_CLEARING", true)).isEqualTo(amount(id));
        assertThat(vnpayRefunds.calls()).hasSize(1);   // không gọi hoàn lần hai
    }
}
