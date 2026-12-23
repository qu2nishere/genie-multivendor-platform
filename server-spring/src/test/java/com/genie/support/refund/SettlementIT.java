package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.payment.ledger.application.LedgerGroup;
import com.genie.payment.ledger.application.LedgerPoster;
import com.genie.payment.ledger.domain.FinancialEventType;
import com.genie.payment.ledger.domain.LedgerAccount;
import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/** Tất toán Gateway Clearing / Shipping Payable / Carrier Claim (policy 9.4; plan sửa sổ cái L06.08). */
class SettlementIT extends RefundTestSupport {

    @Autowired
    LedgerPoster ledgerPoster;

    ResultActions settle(String token, String body) throws Exception {
        return mvc.perform(post("/api/v1/admin/settlements").header(HttpHeaders.AUTHORIZATION, token)
                .header("Idempotency-Key", "s-" + System.nanoTime()).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    long balance(String account) {
        return jdbc.queryForObject("SELECT coalesce(sum(debit - credit), 0) FROM financial_ledger WHERE account = ?",
                BigDecimal.class, account).longValue();
    }

    long bankTx(String content) {
        return jdbc.queryForObject("SELECT id FROM bank_transactions WHERE content = ? ORDER BY id DESC LIMIT 1", Long.class,
                content);
    }

    long ownedByOrder(String code) {
        return jdbc.queryForObject("SELECT count(*) FROM financial_ledger WHERE reference_id = ? AND order_id IS NOT NULL",
                Long.class, code);
    }

    long claimOf(long orderId) {
        return jdbc.queryForObject("SELECT id FROM carrier_claims WHERE order_id = ? ORDER BY id DESC LIMIT 1", Long.class,
                orderId);
    }

    Map<String, Object> claim(long id) {
        return jdbc.queryForMap("SELECT * FROM carrier_claims WHERE id = ?", id);
    }

    /** Đơn VNPay đã giao, sàn phân xử lỗi hãng → khoản đòi OPEN có số sàn đã ứng. */
    long openClaim(long price) throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VNPAY", price, 1);
        long id = openRefund(o, "REFUND_ONLY", 1);
        seller(o.vendor(), id, "reject", "{\"reason\":\"Không lỗi\"}").andExpect(status().isOk());
        me(o.buyer(), id, "escalate", null).andExpect(status().isOk());
        admin(staff, "/disputes/" + id + "/resolve", "{\"outcome\":\"CARRIER_FAULT\",\"verdict\":\"Vỡ do hãng\"}")
                .andExpect(status().isOk());
        return claimOf(o.orderId());
    }

    @Test
    void vnpayPayoutClearsTheGatewayAndBooksTheFee() throws Exception {
        String finance = staffToken("PROCESS_PAYOUT");
        One o = deliveredOrder("VNPAY", 300_000, 1);
        long gross = grandTotal(o.orderId());
        String content = "VNPAY CHUYEN TIEN " + o.orderId();
        sepay("in", gross - 3_000, content).andExpect(status().isOk());
        long tx = bankTx(content);
        long before = balance("GATEWAY_CLEARING");

        settle(finance, "{\"kind\":\"GATEWAY_PAYOUT\",\"bank_transaction_id\":" + tx + ",\"gross_amount\":" + (gross - 3_001) + "}")
                .andExpect(status().isUnprocessableEntity());   // số gộp nhỏ hơn tiền nhận
        settle(finance, "{\"kind\":\"GATEWAY_PAYOUT\",\"bank_transaction_id\":" + tx + ",\"gross_amount\":" + (before + 1) + "}")
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("GNE-PAY-4222"));
        String code = json(settle(finance, "{\"kind\":\"GATEWAY_PAYOUT\",\"bank_transaction_id\":" + tx + ",\"gross_amount\":"
                + gross + "}").andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("POSTED"))
                .andExpect(jsonPath("$.data.difference_amount").value(-3_000)).andReturn(), "$.data.code");

        assertThat(balance("GATEWAY_CLEARING")).isEqualTo(before - gross);
        assertThat(ledger(code, "BANK", false)).isEqualTo(gross - 3_000);
        assertThat(ledger(code, "GATEWAY_FEE_EXPENSE", false)).isEqualTo(3_000);
        assertLedgerBalanced(code);
        assertThat(ownedByOrder(code)).isZero();
        assertThat(jdbc.queryForObject("SELECT matched_type FROM bank_transactions WHERE id = ?", String.class, tx))
                .isEqualTo("SETTLEMENT");
        settle(finance, "{\"kind\":\"GATEWAY_PAYOUT\",\"bank_transaction_id\":" + tx + ",\"gross_amount\":" + gross + "}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("GNE-PAY-4096"));
    }

    @Test
    void carrierPaymentClearsShippingPayableWithoutTouchingOrderLedgers() throws Exception {
        String finance = staffToken("PROCESS_PAYOUT");
        One o = deliveredOrder("VNPAY", 200_000, 1);
        confirmReceipt(o.buyer(), o.orderId()).andExpect(status().isOk());   // ký quỹ đóng → phí ship chốt
        String carrier = jdbc.queryForObject("SELECT coalesce(shipping_carrier, 'GHN') FROM orders WHERE id = ?",
                String.class, o.orderId());
        long owed = jdbc.queryForObject("SELECT sum(credit - debit) FROM financial_ledger WHERE order_id = ? "
                + "AND account = 'SHIPPING_PAYABLE'", BigDecimal.class, o.orderId()).longValue();
        assertThat(owed).isPositive();
        adminGet(finance, "/settlements/carrier-payables?carrier=" + carrier).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.order_id == " + o.orderId() + ")].owed").value((int) owed));

        var created = settle(finance, "{\"kind\":\"CARRIER_PAYMENT\",\"carrier\":\"" + carrier + "\",\"order_ids\":["
                + o.orderId() + "],\"invoice_amount\":" + (owed + 2_000) + "}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.transfer.amount").value((int) (owed + 2_000))).andReturn();
        long id = Long.parseLong(json(created, "$.data.id"));
        String code = json(created, "$.data.code");
        adminGet(finance, "/settlements/carrier-payables?carrier=" + carrier).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.order_id == " + o.orderId() + ")]").isEmpty());   // đang trong phiếu

        sepay("out", owed, "MB chuyen tien TRST" + id).andExpect(status().isOk());   // lệch số hóa đơn
        assertThat(jdbc.queryForObject("SELECT status FROM ledger_settlements WHERE id = ?", String.class, id))
                .isEqualTo("PENDING");
        long payableBefore = balance("SHIPPING_PAYABLE");
        sepay("out", owed + 2_000, "MB chuyen tien TRST" + id).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT status FROM ledger_settlements WHERE id = ?", String.class, id))
                .isEqualTo("POSTED");
        assertThat(ledger(code, "SHIPPING_PAYABLE", false)).isEqualTo(owed);
        assertThat(ledger(code, "MARKETING_EXPENSE", false)).isEqualTo(2_000);
        assertThat(ledger(code, "BANK", true)).isEqualTo(owed + 2_000);
        assertThat(balance("SHIPPING_PAYABLE")).isEqualTo(payableBefore + owed);
        assertThat(ownedByOrder(code)).isZero();   // bẫy: gắn đơn thì lần đóng ký quỹ sau ghi phí ship lần hai

        // trả hãng xong, đơn phát sinh thêm phí → chỉ nợ phần thêm
        new TransactionTemplate(txManager).executeWithoutResult(s -> ledgerPoster.post(LedgerGroup.of("ADJ-" + o.orderId())
                .order(o.orderId()).debit(FinancialEventType.FREESHIP_COST, LedgerAccount.MARKETING_EXPENSE, 5_000)
                .credit(FinancialEventType.FREESHIP_COST, LedgerAccount.SHIPPING_PAYABLE, 5_000).build()));
        adminGet(finance, "/settlements/carrier-payables?carrier=" + carrier).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.order_id == " + o.orderId() + ")].owed").value(5_000));
        long second = Long.parseLong(json(settle(finance, "{\"kind\":\"CARRIER_PAYMENT\",\"carrier\":\"" + carrier
                + "\",\"order_ids\":[" + o.orderId() + "],\"invoice_amount\":5000}").andExpect(status().isOk()).andReturn(),
                "$.data.id"));
        admin(finance, "/settlements/" + second + "/cancel", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
        admin(finance, "/settlements/" + second + "/cancel", null).andExpect(status().isConflict());
        adminGet(finance, "/settlements/carrier-payables?carrier=" + carrier).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.order_id == " + o.orderId() + ")].owed").value(5_000));
    }

    @Test
    void carrierCompensationHandlesShortExactAndExcessPayments() throws Exception {
        String finance = staffToken("PROCESS_PAYOUT");
        long a = openClaim(150_000);
        long advanced = ((BigDecimal) claim(a).get("advanced_amount")).longValue();

        String c1 = "HANG DEN BU A1 " + a;
        sepay("in", advanced - 30_000, c1).andExpect(status().isOk());
        settle(finance, "{\"kind\":\"CARRIER_COMPENSATION\",\"bank_transaction_id\":" + bankTx(c1) + ",\"allocations\":[{\"claim_id\":"
                + a + ",\"amount\":" + (advanced - 30_001) + "}]}").andExpect(status().isUnprocessableEntity());   // lệch tổng
        String code1 = json(settle(finance, "{\"kind\":\"CARRIER_COMPENSATION\",\"bank_transaction_id\":" + bankTx(c1)
                + ",\"allocations\":[{\"claim_id\":" + a + ",\"amount\":" + (advanced - 30_000) + "}],\"accept_shortfall\":false}")
                .andExpect(status().isOk()).andReturn(), "$.data.code");
        assertThat(claim(a).get("status")).isEqualTo("OPEN");   // chờ đền thêm
        assertThat(ledger(code1, "CARRIER_CLAIM_RECEIVABLE", true)).isEqualTo(advanced - 30_000);
        assertThat(ledger(code1, "CARRIER_LOSS_EXPENSE", false)).isZero();

        String c2 = "HANG DEN BU A2 " + a;
        sepay("in", 10_000, c2).andExpect(status().isOk());
        String code2 = json(settle(finance, "{\"kind\":\"CARRIER_COMPENSATION\",\"bank_transaction_id\":" + bankTx(c2)
                + ",\"allocations\":[{\"claim_id\":" + a + ",\"amount\":10000}],\"accept_shortfall\":true}")
                .andExpect(status().isOk()).andReturn(), "$.data.code");
        assertThat(claim(a).get("status")).isEqualTo("SETTLED");
        assertThat(ledger(code2, "CARRIER_LOSS_EXPENSE", false)).isEqualTo(20_000);   // chấp nhận thiếu
        assertThat(ledger(code2, "CARRIER_CLAIM_RECEIVABLE", true)).isEqualTo(30_000);
        assertLedgerBalanced(code2);

        long b = openClaim(160_000);
        long advancedB = ((BigDecimal) claim(b).get("advanced_amount")).longValue();
        String c3 = "HANG DEN BU B " + b;
        sepay("in", advancedB + 25_000, c3).andExpect(status().isOk());
        String code3 = json(settle(finance, "{\"kind\":\"CARRIER_COMPENSATION\",\"bank_transaction_id\":" + bankTx(c3)
                + ",\"allocations\":[{\"claim_id\":" + b + ",\"amount\":" + (advancedB + 25_000) + "}]}")
                .andExpect(status().isOk()).andReturn(), "$.data.code");
        assertThat(claim(b).get("status")).isEqualTo("SETTLED");
        assertThat(ledger(code3, "CARRIER_LOSS_EXPENSE", true)).isEqualTo(25_000);   // đền dư
        assertLedgerBalanced(code3);

        long c = openClaim(170_000);
        long advancedC = ((BigDecimal) claim(c).get("advanced_amount")).longValue();
        mvc.perform(post("/api/v1/admin/carrier-claims/" + c + "/write-off").header(HttpHeaders.AUTHORIZATION, finance)
                        .header("Idempotency-Key", "w-" + c).contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"\"}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(post("/api/v1/admin/carrier-claims/" + c + "/write-off").header(HttpHeaders.AUTHORIZATION, finance)
                        .header("Idempotency-Key", "w2-" + c).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Hãng từ chối bồi thường\"}"))
                .andExpect(status().isNoContent());
        assertThat(claim(c).get("status")).isEqualTo("WRITTEN_OFF");
        assertThat(ledger("CLAIM-" + c, "CARRIER_LOSS_EXPENSE", false)).isEqualTo(advancedC);
    }

    @Test
    void oneBankTransactionCanOnlyBeSettledOnceUnderRace() throws Exception {
        String finance = staffToken("PROCESS_PAYOUT");
        One o = deliveredOrder("VNPAY", 120_000, 1);
        long gross = grandTotal(o.orderId());
        String content = "VNPAY RACE " + o.orderId();
        sepay("in", gross, content).andExpect(status().isOk());
        long tx = bankTx(content);
        String body = "{\"kind\":\"GATEWAY_PAYOUT\",\"bank_transaction_id\":" + tx + ",\"gross_amount\":" + gross + "}";
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> call = () -> {
                start.await();
                return settle(finance, body).andReturn().getResponse().getStatus();
            };
            var x = pool.submit(call);
            var y = pool.submit(call);
            start.countDown();
            assertThat(java.util.List.of(x.get(), y.get())).containsExactlyInAnyOrder(200, 409);
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ledger_settlements WHERE bank_transaction_id = ?",
                Integer.class, tx)).isEqualTo(1);
    }

    @Test
    void financeViewersSeeBalancesButOnlyPayoutStaffSettle() throws Exception {
        String viewer = staffToken("VIEW_FINANCE");
        adminGet(viewer, "/settlements/balances").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.gateway_clearing").isNumber())
                .andExpect(jsonPath("$.data.carrier_claim_receivable").isNumber());
        settle(viewer, "{\"kind\":\"GATEWAY_PAYOUT\",\"bank_transaction_id\":1,\"gross_amount\":1}")
                .andExpect(status().isForbidden());
        adminGet(viewer, "/ledger-entries?event_type=SETTLEMENT&account=CARRIER_LOSS_EXPENSE").andExpect(status().isOk());
        adminGet(viewer, "/ledger-entries?account=NOPE").andExpect(status().isUnprocessableEntity());
    }
}
