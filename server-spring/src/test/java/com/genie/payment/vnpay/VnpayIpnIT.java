package com.genie.payment.vnpay;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.order.reservation.application.ExpiredSessionSweeper;
import com.genie.payment.PaymentTestSupport;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;

/** UC-PAY-01 / 03 / 05 — đặt VNPAY → IPN 6 nhánh, ký quỹ HELD + sổ cái cân, Return chỉ chuyển hướng (plan C3 E05.08). */
class VnpayIpnIT extends PaymentTestSupport {

    @Autowired
    ExpiredSessionSweeper sweeper;

    @Test
    void placingVnpayReturnsSignedGatewayUrlAndReplayKeepsTheSameTransaction() throws Exception {
        long u = buyer();
        long addr = data.address(u, 79, "26740", true);
        long shop = data.shop();
        data.pickup(shop, 79, "26740");
        var sku = data.sku(shop, 300_000, 5);
        long line = addLine(u, sku.variantId(), 1);
        String key = com.genie.support.OrderTestData.key();

        var r = place(u, addr, "VNPAY", key, line).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PAYMENT_PENDING"))
                .andExpect(jsonPath("$.data.payment.method").value("VNPAY"))
                .andExpect(jsonPath("$.data.payment.status").value("PENDING"))
                .andExpect(jsonPath("$.data.payment.payment_url").value(Matchers.startsWith(
                        "http://localhost:8080/api/v1/dev/payments/vnpay/pay?vnp_Amount=")))
                .andReturn();
        long session = Long.parseLong(json(r, "$.data.id"));
        long amount = Long.parseLong(json(r, "$.data.summary.grand_total"));
        String code = latestCode(session);
        String url = json(r, "$.data.payment.payment_url");
        assertThat(url).contains("vnp_TxnRef=" + code).contains("vnp_Amount=" + amount * 100)
                .contains("vnp_SecureHash=").contains("vnp_TmnCode=TESTTMN");
        assertThat(txStatus(code)).isEqualTo("PENDING");

        // gửi lại cùng Idempotency-Key → cùng giao dịch, không thêm dòng
        place(u, addr, "VNPAY", key, line).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.payment.payment_url").value(url));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM payment_transactions WHERE checkout_session_id = ?",
                Integer.class, session)).isEqualTo(1);
        // 6.11 đọc lại khối payment của giao dịch đang chờ
        mvc.perform(get("/api/v1/me/checkout-sessions/" + session).header(HttpHeaders.AUTHORIZATION, auth(u)))
                .andExpect(jsonPath("$.data.payment.payment_url").value(url))
                .andExpect(jsonPath("$.data.payment.status").value("PENDING"));
    }

    @Test
    void successfulIpnPaysEveryOrderHoldsEscrowAndPostsBalancedLedger() throws Exception {
        Placed p = placeTwoShops("VNPAY");
        String code = latestCode(p.sessionId());

        ipn(vnpayCallback(code, p.amount(), true)).andExpect(status().isOk())
                .andExpect(jsonPath("$.RspCode").value("00")).andExpect(jsonPath("$.Message").value("Confirm Success"));

        assertThat(txStatus(code)).isEqualTo("SUCCESS");
        assertThat(jdbc.queryForObject("SELECT gateway_transaction_id FROM payment_transactions WHERE id = ?", String.class,
                Long.parseLong(code.substring(2)))).startsWith("VNPAY:");
        assertThat(jdbc.queryForObject("SELECT status FROM checkout_sessions WHERE id = ?", String.class, p.sessionId()))
                .isEqualTo("COMPLETED");
        assertThat(jdbc.queryForList("SELECT status FROM orders WHERE checkout_session_id = ?", String.class, p.sessionId()))
                .containsOnly("PAID");
        assertThat(jdbc.queryForList("SELECT payment_status FROM orders WHERE checkout_session_id = ?", String.class,
                p.sessionId())).containsOnly("SUCCESS");
        assertThat(data.stock(p.a().variantId())).isEqualTo(8);
        assertThat(data.reserved(p.a().variantId())).isZero();
        assertThat(jdbc.queryForList("SELECT r.status FROM stock_reservations r JOIN orders o ON o.id = r.order_id WHERE "
                + "o.checkout_session_id = ?", String.class, p.sessionId())).containsOnly("CONFIRMED");

        List<Map<String, Object>> escrows = jdbc.queryForList("""
                SELECT e.status, e.funding_source, e.gross_amount, e.gateway_funded_amount, e.funded_at, o.order_code
                FROM escrow_ledgers e JOIN orders o ON o.id = e.order_id WHERE o.checkout_session_id = ? ORDER BY o.id""",
                p.sessionId());
        assertThat(escrows).hasSize(2).allSatisfy(e -> {
            assertThat(e.get("status")).isEqualTo("HELD");
            assertThat(e.get("funding_source")).isEqualTo("ONLINE_GATEWAY");
            assertThat((BigDecimal) e.get("gateway_funded_amount")).isEqualByComparingTo((BigDecimal) e.get("gross_amount"));
            assertThat(e.get("funded_at")).isNotNull();
        });
        // mỗi đơn một nhóm ESCROW_IN cân: Nợ GATEWAY_CLEARING = khách trả / Có ESCROW_LIABILITY + SHIPPING_PAYABLE
        for (Map<String, Object> e : escrows) {
            String orderCode = (String) e.get("order_code");
            Map<String, Object> sums = jdbc.queryForMap("SELECT sum(debit) d, sum(credit) c FROM financial_ledger "
                    + "WHERE reference_id = ?", orderCode);
            assertThat((BigDecimal) sums.get("d")).isEqualByComparingTo((BigDecimal) sums.get("c"));
            assertThat(jdbc.queryForObject("SELECT credit FROM financial_ledger WHERE reference_id = ? AND account = "
                    + "'ESCROW_LIABILITY'", BigDecimal.class, orderCode)).isEqualByComparingTo((BigDecimal) e.get("gross_amount"));
        }
        BigDecimal debit = jdbc.queryForObject("SELECT sum(l.debit) FROM financial_ledger l JOIN orders o ON o.id = l.order_id "
                + "WHERE o.checkout_session_id = ? AND l.account = 'GATEWAY_CLEARING'", BigDecimal.class, p.sessionId());
        assertThat(debit).isEqualByComparingTo(BigDecimal.valueOf(p.amount()));
        // shop nhận thông báo đơn mới, khách nhận thanh toán thành công (sau commit)
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE channel = 'IN_APP' AND user_id = ? AND type = 'PAYMENT_SUCCESS'",
                Integer.class, p.buyer())).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE channel = 'IN_APP' AND user_id = ? AND type = 'NEW_ORDER_FOR_VENDOR'",
                Integer.class, p.a().vendorUserId())).isEqualTo(1);

        // IPN gửi lại → 02, không đổi gì
        int ledgerRows = jdbc.queryForObject("SELECT count(*) FROM financial_ledger", Integer.class);
        ipn(vnpayCallback(code, p.amount(), true)).andExpect(jsonPath("$.RspCode").value("02"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM financial_ledger", Integer.class)).isEqualTo(ledgerRows);
        assertThat(data.stock(p.a().variantId())).isEqualTo(8);
    }

    @Test
    void ipnRejectsBadChecksumUnknownReferenceAndWrongAmount() throws Exception {
        Placed p = placeOneShop("VNPAY", 120_000);
        String code = latestCode(p.sessionId());

        Map<String, String> forged = new java.util.LinkedHashMap<>(vnpayCallback(code, p.amount(), true));
        forged.put("vnp_SecureHash", "00".repeat(64));
        ipn(forged).andExpect(jsonPath("$.RspCode").value("97"));
        ipn(vnpayCallback("TR999999999", p.amount(), true)).andExpect(jsonPath("$.RspCode").value("01"));
        ipn(vnpayCallback("XX1", p.amount(), true)).andExpect(jsonPath("$.RspCode").value("01"));
        ipn(vnpayCallback(code, p.amount() + 1, true)).andExpect(jsonPath("$.RspCode").value("04"));
        assertThat(txStatus(code)).isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("SELECT status FROM checkout_sessions WHERE id = ?", String.class, p.sessionId()))
                .isEqualTo("PAYMENT_PENDING");
    }

    @Test
    void failedPaymentKeepsReservationSoTheBuyerCanRetry() throws Exception {
        Placed p = placeOneShop("VNPAY", 90_000);
        String code = latestCode(p.sessionId());

        ipn(vnpayCallback(code, p.amount(), false)).andExpect(jsonPath("$.RspCode").value("00"));

        assertThat(txStatus(code)).isEqualTo("FAILED");
        assertThat(jdbc.queryForObject("SELECT status FROM checkout_sessions WHERE id = ?", String.class, p.sessionId()))
                .isEqualTo("PAYMENT_PENDING");
        assertThat(jdbc.queryForObject("SELECT status || ':' || payment_status FROM orders WHERE checkout_session_id = ?",
                String.class, p.sessionId())).isEqualTo("PENDING_PAYMENT:FAILED");
        assertThat(data.reserved(p.a().variantId())).isEqualTo(1);   // giữ chỗ vẫn còn (D7)
        assertThat(jdbc.queryForObject("SELECT count(*) FROM escrow_ledgers e JOIN orders o ON o.id = e.order_id WHERE "
                + "o.checkout_session_id = ?", Integer.class, p.sessionId())).isZero();
        mvc.perform(get("/api/v1/me/checkout-sessions/" + p.sessionId()).header(HttpHeaders.AUTHORIZATION, auth(p.buyer())))
                .andExpect(jsonPath("$.data.payment.status").value("FAILED"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE channel = 'IN_APP' AND user_id = ? AND type = 'PAYMENT_FAILED'",
                Integer.class, p.buyer())).isEqualTo(1);
    }

    @Test
    void returnUrlOnlyRedirectsAndNeverChangesState() throws Exception {
        Placed p = placeOneShop("VNPAY", 80_000);
        String code = latestCode(p.sessionId());

        mvc.perform(withParams(get("/api/v1/payments/vnpay/return"), vnpayCallback(code, p.amount(), true)))
                .andExpect(status().isFound())
                .andExpect(header().string(HttpHeaders.LOCATION, "http://localhost:4321/checkout/result?session="
                        + p.sessionId() + "&session_id=" + p.sessionId() + "&result=success"));
        assertThat(txStatus(code)).isEqualTo("PENDING");   // chỉ IPN mới đổi trạng thái (N4)

        Map<String, String> forged = new java.util.LinkedHashMap<>(vnpayCallback(code, p.amount(), true));
        forged.put("vnp_SecureHash", "ab".repeat(64));
        mvc.perform(withParams(get("/api/v1/payments/vnpay/return"), forged))
                .andExpect(header().string(HttpHeaders.LOCATION, Matchers.endsWith("result=invalid")));
    }

    @Test
    void moneyArrivingAfterTheSessionWasCancelledIsRecordedForRefund() throws Exception {
        Placed p = placeOneShop("VNPAY", 70_000);
        String code = latestCode(p.sessionId());
        clock.advance(Duration.ofMinutes(16));
        sweeper.run();   // phiên quá hạn → đơn AUTO_CANCELLED, giữ chỗ nhả
        assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE checkout_session_id = ?", String.class,
                p.sessionId())).isEqualTo("AUTO_CANCELLED");
        int alerts = jdbc.queryForObject("SELECT count(*) FROM admin_notifications WHERE type = 'SYSTEM_ALERT'", Integer.class);

        ipn(vnpayCallback(code, p.amount(), true)).andExpect(jsonPath("$.RspCode").value("00"));

        // plan sửa sổ cái L05: mở lệnh hoàn LATE_PAYMENT và gọi VNPay ngay sau commit (cổng giả trả thành công)
        assertThat(txStatus(code)).isEqualTo("REFUNDED");
        assertThat(jdbc.queryForObject("SELECT purpose FROM payment_refunds WHERE source_payment_transaction_id = ?",
                String.class, Long.parseLong(code.substring(2)))).isEqualTo("LATE_PAYMENT");
        assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE checkout_session_id = ?", String.class,
                p.sessionId())).isEqualTo("AUTO_CANCELLED");
        assertThat(jdbc.queryForObject("SELECT credit FROM financial_ledger WHERE reference_id = ? AND account = "
                + "'CUSTOMER_REFUND_PAYABLE'", BigDecimal.class, code)).isEqualByComparingTo(BigDecimal.valueOf(p.amount()));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM admin_notifications WHERE type = 'SYSTEM_ALERT'", Integer.class))
                .isEqualTo(alerts + 1);
    }
}
