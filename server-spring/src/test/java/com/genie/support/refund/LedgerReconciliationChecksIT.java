package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.payment.ledger.application.LedgerGroup;
import com.genie.payment.ledger.application.LedgerPoster;
import com.genie.payment.ledger.application.LedgerReconciliationJob;
import com.genie.payment.ledger.domain.FinancialEventType;
import com.genie.payment.ledger.domain.LedgerAccount;
import com.genie.shipping.shipment.application.CarrierWebhookService;
import com.genie.shipping.shipment.domain.CarrierType;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Tám phép kiểm của đối soát hằng đêm (plan sửa sổ cái L08.06): mỗi phép một ca sai cố ý và một ca sạch. CSDL test dùng
 * chung nên khẳng định "có / không có" đối tượng của chính ca đó; phép kiểm tổng so số trong bản tin rồi ghi bút toán đảo.
 */
class LedgerReconciliationChecksIT extends RefundTestSupport {

    @Autowired
    LedgerReconciliationJob job;

    @Autowired
    LedgerPoster ledgerPoster;

    @Autowired
    CarrierWebhookService carrier;

    void book(LedgerGroup g) {
        new TransactionTemplate(txManager).executeWithoutResult(s -> ledgerPoster.post(g));
    }

    long balance(String account, boolean creditNormal) {
        long net = jdbc.queryForObject("SELECT coalesce(sum(debit - credit), 0) FROM financial_ledger WHERE account = ?",
                BigDecimal.class, account).longValue();
        return creditNormal ? -net : net;
    }

    @Test
    void walletAndEscrowChecksCatchMissingEntries() throws Exception {
        One clean = deliveredOrder("VNPAY", 110_000, 1);
        confirmReceipt(clean.buyer(), clean.orderId()).andExpect(status().isOk());
        One bad = deliveredOrder("VNPAY", 111_000, 1);
        confirmReceipt(bad.buyer(), bad.orderId()).andExpect(status().isOk());
        // ví nhận thêm mà không có dòng ví / bút toán tương ứng → lệch ví ↔ VENDOR_PAYABLE; ký quỹ đóng còn ESCROW_LIABILITY
        book(LedgerGroup.of("TAMPER-" + bad.orderId()).order(bad.orderId()).vendor(bad.vendor())
                .debit(FinancialEventType.REFUND, LedgerAccount.MARKETING_EXPENSE, 1_000)
                .credit(FinancialEventType.REFUND, LedgerAccount.VENDOR_PAYABLE, 500)
                .credit(FinancialEventType.REFUND, LedgerAccount.ESCROW_LIABILITY, 500).build());

        LedgerReconciliationJob.Report r = job.run();
        assertThat(r.of(LedgerReconciliationJob.VENDOR_PAYABLE_MISMATCH)).contains(String.valueOf(bad.vendor()))
                .doesNotContain(String.valueOf(clean.vendor()));
        assertThat(r.of(LedgerReconciliationJob.CLOSED_ESCROW_LIABILITY)).contains(String.valueOf(bad.orderId()))
                .doesNotContain(String.valueOf(clean.orderId()));
        assertThat(jdbc.queryForObject("SELECT content FROM admin_notifications WHERE type = 'ESCROW_DISCREPANCY' "
                + "ORDER BY id DESC LIMIT 1", String.class)).contains("Đơn đã xong nhưng sổ cái còn ghi tiền đang giữ");
    }

    @Test
    void stuckHeldEscrowIsReported() throws Exception {
        One released = deliveredOrder("VNPAY", 112_000, 1);
        confirmReceipt(released.buyer(), released.orderId()).andExpect(status().isOk());
        One stuck = deliveredOrder("VNPAY", 113_000, 1);
        // tái hiện lỗi 1 bằng SQL: đơn REFUNDED, ký quỹ HELD không có hạn giải ngân / quyền nhận tiền
        jdbc.update("UPDATE orders SET status = 'REFUNDED' WHERE id = ?", stuck.orderId());
        jdbc.update("UPDATE escrow_ledgers SET release_eligible_at = NULL, vendor_entitled_at = NULL WHERE order_id = ?",
                stuck.orderId());
        LedgerReconciliationJob.Report r = job.run();
        assertThat(r.of(LedgerReconciliationJob.STUCK_HELD_ESCROW)).contains(String.valueOf(stuck.orderId()))
                .doesNotContain(String.valueOf(released.orderId()));
    }

    /** Khách hủy đơn VietQR đã trả: ký quỹ còn HELD tới khi nhân viên chuyển khoản hoàn xong — đang làm, không phải kẹt. */
    @Test
    void heldEscrowWaitingForTheRefundTransferIsNotStuck() throws Exception {
        long buyer = buyer();
        long address = data.address(buyer, 79, "26740", true);
        long shop = data.shop();
        data.pickup(shop, 79, "26740");
        long line = addLine(buyer, data.sku(shop, 114_000, 5).variantId(), 1);
        var placed = place(buyer, address, "VIETQR", line).andExpect(status().isCreated()).andReturn();
        long session = Long.parseLong(json(placed, "$.data.id"));
        sepay("in", Long.parseLong(json(placed, "$.data.summary.grand_total")), latestCode(session))
                .andExpect(status().isOk());
        long order = jdbc.queryForObject("SELECT id FROM orders WHERE checkout_session_id = ?", Long.class, session);
        mvc.perform(post("/api/v1/me/orders/" + order + "/cancel").header(HttpHeaders.AUTHORIZATION, auth(buyer))
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason_code\":\"CHANGE_OF_MIND\"}"))
                .andExpect(status().isOk());
        assertThat(escrow(order)).containsEntry("status", "HELD");

        assertThat(job.run().of(LedgerReconciliationJob.STUCK_HELD_ESCROW)).doesNotContain(String.valueOf(order));

        // lệnh hoàn hỏng thì không còn ai đang xử lý → phải báo
        jdbc.update("UPDATE payment_refunds SET status = 'FAILED' WHERE refund_request_id IN "
                + "(SELECT id FROM refund_requests WHERE order_id = ?)", order);
        assertThat(job.run().of(LedgerReconciliationJob.STUCK_HELD_ESCROW)).contains(String.valueOf(order));
    }

    @Test
    void outgoingMoneyAndRefundsWaitingTooLongAreReported() throws Exception {
        sepay("out", 123_456, "MB chuyen tien TRRF999999999").andExpect(status().isOk());   // tiền ra không khớp lệnh nào
        long out = jdbc.queryForObject("SELECT max(id) FROM bank_transactions WHERE content LIKE '%TRRF999999999'", Long.class);
        assertThat(job.run().of(LedgerReconciliationJob.UNMATCHED_OUTGOING)).doesNotContain(String.valueOf(out));   // < 1 giờ
        jdbc.update("UPDATE bank_transactions SET created_at = now() - interval '2 hours' WHERE id = ?", out);

        One o = deliveredOrder("VIETQR", 114_000, 1);
        long rr = openRefund(o, "REFUND_ONLY", 1);
        seller(o.vendor(), rr, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
        long pr = ((Number) paymentRefund(rr).get("id")).longValue();
        assertThat(job.run().of(LedgerReconciliationJob.REFUND_PENDING_TOO_LONG)).doesNotContain(String.valueOf(pr));
        jdbc.update("UPDATE payment_refunds SET created_at = now() - interval '4 days' WHERE id = ?", pr);

        LedgerReconciliationJob.Report r = job.run();
        assertThat(r.of(LedgerReconciliationJob.UNMATCHED_OUTGOING)).contains(String.valueOf(out));
        assertThat(r.of(LedgerReconciliationJob.REFUND_PENDING_TOO_LONG)).contains(String.valueOf(pr));
    }

    @Test
    void lostShipmentWithoutClaimIsReported() throws Exception {
        One withClaim = deliveredOrder("VNPAY", 115_000, 1);
        jdbc.update("UPDATE orders SET status = 'DELIVERING', delivered_at = NULL WHERE id = ?", withClaim.orderId());
        jdbc.update("UPDATE shipment_trackings SET status = 'IN_TRANSIT' WHERE order_id = ?", withClaim.orderId());
        carrier.apply(CarrierType.GHN, "GHN" + withClaim.orderId(), "lost", now(), "Kho", "lost");   // đường thật: có khoản đòi
        One bare = deliveredOrder("VNPAY", 116_000, 1);
        jdbc.update("UPDATE shipment_trackings SET status = 'LOST' WHERE order_id = ?", bare.orderId());   // dữ liệu trước V43

        Map<String, Object> s1 = jdbc.queryForMap("SELECT id FROM shipment_trackings WHERE order_id = ?", withClaim.orderId());
        Map<String, Object> s2 = jdbc.queryForMap("SELECT id FROM shipment_trackings WHERE order_id = ?", bare.orderId());
        List<String> lost = job.run().of(LedgerReconciliationJob.LOST_WITHOUT_CLAIM);
        assertThat(lost).contains(String.valueOf(s2.get("id"))).doesNotContain(String.valueOf(s1.get("id")));
    }

    @Test
    void claimAndCustomerRefundTotalsMustMatchTheirAccounts() {
        long claimLedger = balance("CARRIER_CLAIM_RECEIVABLE", false);
        long owedLedger = balance("CUSTOMER_REFUND_PAYABLE", true);
        book(LedgerGroup.of("TAMPER-CLAIM")
                .debit(FinancialEventType.REFUND, LedgerAccount.CARRIER_CLAIM_RECEIVABLE, 777)
                .credit(FinancialEventType.REFUND, LedgerAccount.BANK, 777).build());
        book(LedgerGroup.of("TAMPER-OWED")
                .debit(FinancialEventType.REFUND, LedgerAccount.BANK, 555)
                .credit(FinancialEventType.REFUND, LedgerAccount.CUSTOMER_REFUND_PAYABLE, 555).build());
        try {
            LedgerReconciliationJob.Report r = job.run();
            assertThat(r.of(LedgerReconciliationJob.CLAIM_LEDGER_MISMATCH)).singleElement().asString()
                    .contains("sổ " + (claimLedger + 777));
            assertThat(r.of(LedgerReconciliationJob.CUSTOMER_REFUND_MISMATCH)).singleElement().asString()
                    .contains("sổ " + (owedLedger + 555));
        } finally {
            // bút toán đảo — không để sai lệch lại cho các test khác (sổ chỉ ghi thêm)
            book(LedgerGroup.of("TAMPER-CLAIM-REV")
                    .debit(FinancialEventType.REFUND, LedgerAccount.BANK, 777)
                    .credit(FinancialEventType.REFUND, LedgerAccount.CARRIER_CLAIM_RECEIVABLE, 777).build());
            book(LedgerGroup.of("TAMPER-OWED-REV")
                    .debit(FinancialEventType.REFUND, LedgerAccount.CUSTOMER_REFUND_PAYABLE, 555)
                    .credit(FinancialEventType.REFUND, LedgerAccount.BANK, 555).build());
        }
    }

    @Test
    void financeStaffCanRunItByHand() throws Exception {
        mvc.perform(post("/api/v1/admin/ledger-reconciliation").header(HttpHeaders.AUTHORIZATION, staffToken("VIEW_FINANCE")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.findings.STUCK_HELD_ESCROW").isArray());
        mvc.perform(post("/api/v1/admin/ledger-reconciliation").header(HttpHeaders.AUTHORIZATION, staffToken("HANDLE_DISPUTE")))
                .andExpect(status().isForbidden());
    }
}
