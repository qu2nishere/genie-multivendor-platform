package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.payment.escrow.application.EscrowReleaseJob;
import com.genie.payment.ledger.application.LedgerReconciliationJob;
import com.genie.shipping.shipment.application.CarrierWebhookService;
import com.genie.shipping.shipment.domain.CarrierType;
import com.genie.support.OrderTestData;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Bất biến toàn hệ thống (plan sửa sổ cái L09.01): một loạt đơn đủ mọi kết cục — giao xong, hủy, hoàn sau giao, thất lạc
 * (trả trước và COD), trả trùng — rồi tất toán cổng, hãng vận chuyển và khoản đòi hãng. Sau cùng mọi tài khoản trung gian
 * của nhóm bút toán này phải về 0, nhóm cân Nợ / Có, và tài khoản BANK khớp đúng tiền ra / vào ngân hàng đã gửi.
 *
 * <p>CSDL test dùng chung giữa các IT nên không so số dư toàn sổ: phạm vi là mọi tham chiếu có dòng gắn các đơn ở đây,
 * cộng phiếu tất toán và lệnh hoàn trả trùng (hai loại này cố ý không gắn {@code order_id}).
 */
class LedgerInvariantIT extends RefundTestSupport {

    /**
     * Tài khoản trung gian — tiền chỉ "đi qua", tất toán xong phải về 0 (policy 9.4). {@code VENDOR_RECEIVABLE} không thuộc
     * nhóm này: đó là nợ thật của shop, trừ dần vào lần Release sau, nên được so với {@code vendor_debts} còn mở.
     */
    static final List<String> INTERMEDIATE = List.of("ESCROW_LIABILITY", "GATEWAY_CLEARING", "SHIPPING_PAYABLE",
            "CUSTOMER_REFUND_PAYABLE", "CARRIER_CLAIM_RECEIVABLE", "COD_RECEIVABLE");

    @Autowired
    CarrierWebhookService carrier;

    @Autowired
    EscrowReleaseJob releaseJob;

    @Autowired
    LedgerReconciliationJob reconciliation;

    final List<Long> orders = new ArrayList<>();
    final Set<String> extraRefs = new LinkedHashSet<>();
    /** Tiền ròng đã vào ngân hàng của sàn theo các lệnh SePay của test (vào − ra). */
    long bankNet;

    ResultActions bank(String type, long amount, String content) throws Exception {
        bankNet += "in".equals(type) ? amount : -amount;
        return sepay(type, amount, content).andExpect(status().isOk());
    }

    ResultActions settle(String token, String body) throws Exception {
        return mvc.perform(post("/api/v1/admin/settlements").header(HttpHeaders.AUTHORIZATION, token)
                .header("Idempotency-Key", "inv-" + System.nanoTime()).contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    long bankTx(String content) {
        return jdbc.queryForObject("SELECT id FROM bank_transactions WHERE content = ? ORDER BY id DESC LIMIT 1",
                Long.class, content);
    }

    /** Đơn đã trả (hoặc COD), hãng đã lấy hàng và đang giao. */
    One inTransit(String method, long price) throws Exception {
        long u = buyer();
        long addr = data.address(u, 79, "26740", true);
        long shop = data.shop();
        data.pickup(shop, 79, "26740");
        OrderTestData.Sku sku = data.sku(shop, price, 50);
        long line = addLine(u, sku.variantId(), 1);
        var r = place(u, addr, method, line).andExpect(status().isCreated()).andReturn();
        long session = Long.parseLong(json(r, "$.data.id"));
        long total = Long.parseLong(json(r, "$.data.summary.grand_total"));
        if ("VNPAY".equals(method)) {
            ipn(vnpayCallback(latestCode(session), total, true));
        }
        long orderId = jdbc.queryForObject("SELECT id FROM orders WHERE checkout_session_id = ?", Long.class, session);
        shipment(orderId, now().minusDays(1));
        setStatus(orderId, "DELIVERING");
        return new One(orderId, u, shop, sku.variantId(), session);
    }

    long confirmLost(String staff, One o) throws Exception {
        carrier.apply(CarrierType.GHN, "GHN" + o.orderId(), "lost", now(), "Kho", "lost");
        long claim = jdbc.queryForObject("SELECT id FROM carrier_claims WHERE order_id = ? ORDER BY id DESC LIMIT 1",
                Long.class, o.orderId());
        mvc.perform(post("/api/v1/admin/carrier-claims/" + claim + "/confirm").header(HttpHeaders.AUTHORIZATION, staff)
                .header("Idempotency-Key", "inv-confirm-" + claim)).andExpect(status().isOk());
        return claim;
    }

    long advanced(long claim) {
        return jdbc.queryForObject("SELECT advanced_amount FROM carrier_claims WHERE id = ?", BigDecimal.class, claim)
                .longValue();
    }

    /** Tham chiếu trong phạm vi: mọi tham chiếu có dòng gắn đơn của test + tham chiếu thêm (phiếu tất toán, TRDP…). */
    List<String> scope() {
        String ids = orders.stream().map(String::valueOf).collect(Collectors.joining(","));
        Set<String> refs = new LinkedHashSet<>(jdbc.queryForList(
                "SELECT DISTINCT reference_id FROM financial_ledger WHERE order_id IN (" + ids + ")", String.class));
        refs.addAll(extraRefs);
        return new ArrayList<>(refs);
    }

    Map<String, Long> balances(List<String> refs) {
        String in = refs.stream().map(r -> "?").collect(Collectors.joining(","));
        Map<String, Long> out = new LinkedHashMap<>();
        jdbc.query("SELECT account, sum(debit - credit) AS net FROM financial_ledger WHERE reference_id IN (" + in + ") "
                + "GROUP BY account", rs -> {
                    out.put(rs.getString("account"), rs.getBigDecimal("net").longValue());
                }, refs.toArray());
        return out;
    }

    @Test
    void everyIntermediateAccountSettlesToZeroAcrossMixedOutcomes() throws Exception {
        String disputes = staffToken("HANDLE_DISPUTE");
        String finance = staffToken("PROCESS_PAYOUT");

        // 1. VNPay giao xong, khách xác nhận → ký quỹ giải ngân cho shop
        One delivered = deliveredOrder("VNPAY", 210_000, 1);
        confirmReceipt(delivered.buyer(), delivered.orderId()).andExpect(status().isOk());
        orders.add(delivered.orderId());

        // 2. VNPay đã trả rồi khách hủy trước khi giao → hoàn qua cổng
        One cancelled = paidVnpay(130_000);
        cancel(cancelled.buyer(), cancelled.orderId(), "CHANGE_OF_MIND", null).andExpect(status().isOk());
        assertThat(escrowStatus(cancelled.orderId())).isEqualTo("REFUNDED");
        orders.add(cancelled.orderId());

        // 3. VietQR giao xong, shop đồng ý hoàn tiền → sàn chuyển khoản TRRF
        One returned = deliveredOrder("VIETQR", 160_000, 1);
        bankNet += grandTotal(returned.orderId());   // tiền khách chuyển vào lúc đặt (deliveredOrder gửi SePay)
        long rr = openRefund(returned, "REFUND_ONLY", 1);
        seller(returned.vendor(), rr, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
        long refundAmount = ((BigDecimal) rr(rr).get("refund_amount")).longValue();
        bank("out", refundAmount, "MB chuyen tien TRRF" + rr);
        assertThat(rrStatus(rr)).isEqualTo("REFUNDED");
        orders.add(returned.orderId());

        // 4. VNPay thất lạc chiều đi → sàn ứng hoàn khách, shop vẫn nhận, mở khoản đòi hãng
        One lostPrepaid = inTransit("VNPAY", 300_000);
        long claimA = confirmLost(disputes, lostPrepaid);
        orders.add(lostPrepaid.orderId());

        // 5. COD thất lạc → khách chưa trả gì, khoản đòi hãng nạp ký quỹ cho shop
        One lostCod = inTransit("COD", 250_000);
        long claimB = confirmLost(disputes, lostCod);
        orders.add(lostCod.orderId());

        // 6. Khách trả VNPay hai lần cho một phiên → lần thừa hoàn ngay (TRDP), đơn thật giao xong
        One dup = paidVnpay(90_000);
        long total = grandTotal(dup.orderId());
        long extra = jdbc.queryForObject("""
                INSERT INTO payment_transactions (checkout_session_id, idempotency_key, amount, refunded_amount,
                                                  payment_method, status, version, created_at)
                VALUES (?, ?, ?, 0, 'VNPAY', 'PENDING', 0, now()) RETURNING id""", Long.class, dup.sessionId(),
                "inv-attempt-" + System.nanoTime(), total);
        ipn(vnpayCallback("TR" + extra, total, true));
        Map<String, Object> dupRefund = jdbc.queryForMap(
                "SELECT * FROM payment_refunds WHERE source_payment_transaction_id = ?", extra);
        assertThat(dupRefund.get("status")).isEqualTo("SUCCESS");
        extraRefs.add("TR" + extra);
        extraRefs.add("TRDP" + dupRefund.get("id"));
        shipment(dup.orderId(), now().minusDays(2));
        delivered(dup.orderId(), now().minusDays(1));
        confirmReceipt(dup.buyer(), dup.orderId()).andExpect(status().isOk());
        orders.add(dup.orderId());

        releaseJob.run();

        // 7. Tất toán: trả hãng phí ship theo từng hãng
        Map<String, List<Long>> byCarrier = new LinkedHashMap<>();
        Map<String, Long> invoice = new LinkedHashMap<>();
        for (long id : orders) {
            long owed = jdbc.queryForObject("SELECT coalesce(sum(credit - debit), 0) FROM financial_ledger "
                    + "WHERE order_id = ? AND account = 'SHIPPING_PAYABLE'", BigDecimal.class, id).longValue();
            if (owed > 0) {
                String c = jdbc.queryForObject("SELECT coalesce(shipping_carrier, 'GHN') FROM orders WHERE id = ?",
                        String.class, id);
                byCarrier.computeIfAbsent(c, k -> new ArrayList<>()).add(id);
                invoice.merge(c, owed, Long::sum);
            }
        }
        assertThat(byCarrier).isNotEmpty();
        for (var e : byCarrier.entrySet()) {
            var created = settle(finance, "{\"kind\":\"CARRIER_PAYMENT\",\"carrier\":\"" + e.getKey()
                    + "\",\"order_ids\":" + e.getValue() + ",\"invoice_amount\":" + invoice.get(e.getKey()) + "}")
                    .andExpect(status().isOk()).andReturn();
            long id = Long.parseLong(json(created, "$.data.id"));
            extraRefs.add(json(created, "$.data.code"));
            bank("out", invoice.get(e.getKey()), "MB chuyen tien TRST" + id);
            assertThat(jdbc.queryForObject("SELECT status FROM ledger_settlements WHERE id = ?", String.class, id))
                    .isEqualTo("POSTED");
        }

        // 8. Tất toán: hãng đền hai khoản thất lạc trong một lần chuyển (đền thiếu 10.000đ, sàn chấp nhận)
        long a = advanced(claimA);
        long b = advanced(claimB);
        String compensation = "HANG DEN BU INV " + claimA + "-" + claimB;
        bank("in", a + b - 10_000, compensation);
        extraRefs.add(json(settle(finance, "{\"kind\":\"CARRIER_COMPENSATION\",\"bank_transaction_id\":"
                + bankTx(compensation) + ",\"allocations\":[{\"claim_id\":" + claimA + ",\"amount\":" + a
                + "},{\"claim_id\":" + claimB + ",\"amount\":" + (b - 10_000) + "}],\"accept_shortfall\":true}")
                .andExpect(status().isOk()).andReturn(), "$.data.code"));

        // 9. Tất toán: VNPay chuyển về phần còn giữ của nhóm đơn, trừ 4.000đ phí cổng
        long clearing = balances(scope()).getOrDefault("GATEWAY_CLEARING", 0L);
        assertThat(clearing).isPositive();
        String payout = "VNPAY CHUYEN TIEN INV " + delivered.orderId();
        bank("in", clearing - 4_000, payout);
        extraRefs.add(json(settle(finance, "{\"kind\":\"GATEWAY_PAYOUT\",\"bank_transaction_id\":" + bankTx(payout)
                + ",\"gross_amount\":" + clearing + "}").andExpect(status().isOk()).andReturn(), "$.data.code"));

        // ===== bất biến =====
        List<String> refs = scope();
        Map<String, Long> net = balances(refs);
        for (String account : INTERMEDIATE) {
            assertThat(net.getOrDefault(account, 0L)).as("số dư %s của nhóm bút toán", account).isZero();
        }
        String ids = orders.stream().map(String::valueOf).collect(Collectors.joining(","));
        long openDebts = jdbc.queryForObject("SELECT coalesce(sum(remaining), 0) FROM vendor_debts WHERE order_id IN ("
                + ids + ")", BigDecimal.class).longValue();
        assertThat(net.getOrDefault("VENDOR_RECEIVABLE", 0L)).as("nợ shop khớp vendor_debts còn mở").isEqualTo(openDebts);
        assertThat(net.values().stream().mapToLong(Long::longValue).sum()).as("nhóm bút toán cân Nợ / Có").isZero();
        assertThat(net.getOrDefault("BANK", 0L)).as("BANK khớp tiền ra / vào ngân hàng").isEqualTo(bankNet);
        assertThat(net.getOrDefault("CARRIER_LOSS_EXPENSE", 0L)).isEqualTo(10_000);
        assertThat(net.getOrDefault("GATEWAY_FEE_EXPENSE", 0L)).isGreaterThanOrEqualTo(4_000);
        assertThat(net.getOrDefault("VENDOR_PAYABLE", 0L)).isNegative();   // shop có tiền trong ví, chờ rút
        for (long id : orders) {
            assertThat(escrowStatus(id)).as("ký quỹ đơn %d đã đóng", id).isIn("RELEASED", "REFUNDED");
        }
        assertThat(jdbc.queryForList("SELECT status FROM carrier_claims WHERE id IN (?, ?)", String.class, claimA, claimB))
                .containsOnly("SETTLED");

        // đối soát hằng đêm không nêu đơn nào của nhóm
        LedgerReconciliationJob.Report report = reconciliation.run();
        List<String> codes = jdbc.queryForList("SELECT order_code FROM orders WHERE id IN (" + ids + ")", String.class);
        List<String> mentioned = report.findings().values().stream().flatMap(List::stream)
                .filter(f -> codes.stream().anyMatch(f::contains)).toList();
        assertThat(mentioned).isEmpty();
        assertThat(report.unbalancedReferences()).doesNotContainAnyElementsOf(refs);
    }
}
