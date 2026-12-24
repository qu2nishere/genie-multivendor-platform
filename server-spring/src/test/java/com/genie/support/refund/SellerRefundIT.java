package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

/** UC-SUP-02 — shop xử lý yêu cầu; UC-SUP-04 hoàn VNPay (plan C8 D6, D10, D12, U04.05, U05.05). */
class SellerRefundIT extends RefundTestSupport {

    @Test
    void evidenceRoundThenApproveRefundsPartOfTheOrderThroughVnpay() throws Exception {
        One o = deliveredOrder("VNPAY", 150_000, 2);
        long id = openRefund(o, "REFUND_ONLY", 1);
        mvc.perform(get("/api/v1/seller/refund-requests").header(HttpHeaders.AUTHORIZATION, vendorAuth(o.vendor())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].id").value(id))
                .andExpect(jsonPath("$.data[0].evidence.length()").value(2));

        seller(o.vendor(), id, "request-evidence", "{\"message\":\"Quay rõ phần lỗi\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("AWAITING_EVIDENCE"))
                .andExpect(jsonPath("$.data.evidence_requested").value(true));
        seller(o.vendor(), id, "request-evidence", "{\"message\":\"Lần hai\"}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GNE-SUP-4091"));
        me(o.buyer(), id, "evidence", "{\"evidence\":[{\"object_key\":\"" + upload(o.buyer(), "jpg") + "\"}]}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("REQUESTED"));

        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());

        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
        assertThat(paymentRefund(id).get("status")).isEqualTo("SUCCESS");
        assertThat(vnpayRefunds.calls()).hasSize(1);
        assertThat(vnpayRefunds.calls().getFirst().full()).isFalse();
        assertThat(orderStatus(o.orderId())).isEqualTo("PARTIALLY_REFUNDED");
        assertThat(refunded(o.orderId())).isEqualTo(150_000);
        assertThat(escrowStatus(o.orderId())).isEqualTo("HELD");
        assertThat(((java.math.BigDecimal) escrow(o.orderId()).get("gross_amount")).longValue()).isEqualTo(150_000);
        assertLedgerBalanced("TRRF" + id);
        assertThat(ledger("TRRF" + id, "GATEWAY_CLEARING", true)).isEqualTo(150_000);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM system_logs WHERE action_type = 'REFUND_PROCESSED' "
                + "AND reference_id = ?", Integer.class, String.valueOf(id))).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE channel = 'IN_APP' AND user_id = ? AND type = 'REFUND_PROCESSED'",
                Integer.class, o.buyer())).isEqualTo(1);
    }

    @Test
    void fullRefundClosesOrderEscrowAndTransaction() throws Exception {
        One o = deliveredOrder("VNPAY", 99_000, 1);
        long id = openRefund(o, "REFUND_ONLY", 1);
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REFUNDED"));
        assertThat(orderStatus(o.orderId())).isEqualTo("REFUNDED");
        assertThat(refunded(o.orderId())).isEqualTo(grandTotal(o.orderId()));   // cả phí ship (trả cả đơn)
        assertThat(escrowStatus(o.orderId())).isEqualTo("REFUNDED");
        assertThat(vnpayRefunds.calls().getFirst().full()).isTrue();
        assertThat(jdbc.queryForObject("SELECT status FROM payment_transactions WHERE checkout_session_id = ? "
                + "AND status <> 'CANCELLED'", String.class, o.sessionId())).isEqualTo("REFUNDED");
        assertLedgerBalanced("TRRF" + id);
    }

    @Test
    void rejectKeepsReturnOpenUntilCustomerEscalatesOrAccepts() throws Exception {
        One o = deliveredOrder("VNPAY", 80_000, 1);
        long id = openRefund(o, "REFUND_ONLY", 1);
        seller(o.vendor(), id, "reject", "{\"reason\":\"\"}").andExpect(status().isUnprocessableEntity());
        seller(o.vendor(), id, "reject", "{\"reason\":\"Hàng nguyên vẹn khi giao\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SHOP_REJECTED"));
        assertThat(orderStatus(o.orderId())).isEqualTo("RETURN_REQUESTED");
        me(o.buyer(), id, "escalate", null).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("DISPUTED"));
        assertThat(rr(id).get("escalated_by")).isEqualTo("CUSTOMER");
        assertThat(rr(id).get("disputed_at")).isNotNull();

        One p = deliveredOrder("VNPAY", 81_000, 1);
        long id2 = openRefund(p, "REFUND_ONLY", 1);
        seller(p.vendor(), id2, "reject", "{\"reason\":\"Không lỗi\"}").andExpect(status().isOk());
        assertClosure(p, id2, null, "SHOP", "Không lỗi");
        me(p.buyer(), id2, "accept-rejection", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"));
        assertThat(orderStatus(p.orderId())).isEqualTo("COMPLETED");
        assertClosure(p, id2, "ACCEPTED_REJECTION", "SHOP", "Không lỗi");
        assertThat(escrowStatus(p.orderId())).isEqualTo("HELD");   // EscrowReleaseJob giải ngân khi tới hạn
    }

    @Test
    void wrongStepsAndOtherShopsAreRefused() throws Exception {
        One o = deliveredOrder("VNPAY", 70_000, 1);
        long id = openRefund(o, "REFUND_ONLY", 1);
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_WITH_RETURN\"}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GNE-SUP-4093"));
        seller(o.vendor(), id, "confirm-return-received", null).andExpect(status().isConflict());
        One other = deliveredOrder("VNPAY", 71_000, 1);
        seller(other.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isNotFound());
        me(o.buyer(), id, "accept-rejection", null).andExpect(status().isConflict());
        assertThat(rrStatus(id)).isEqualTo("REQUESTED");
    }

    @Test
    void shopCanEscalateAndAttachItsOwnEvidence() throws Exception {
        One o = deliveredOrder("VNPAY", 60_000, 1);
        long id = openRefund(o, "REFUND_ONLY", 1);
        seller(o.vendor(), id, "evidence", "{\"evidence\":[{\"object_key\":\"" + upload(o.vendor(), "mp4") + "\"}]}")
                .andExpect(status().isOk());
        seller(o.vendor(), id, "escalate", null).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("DISPUTED"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refund_evidences WHERE refund_request_id = ? "
                + "AND uploaded_by_role = 'VENDOR'", Integer.class, id)).isEqualTo(1);
        assertThat(rr(id).get("escalated_by")).isEqualTo("VENDOR");
    }
}
