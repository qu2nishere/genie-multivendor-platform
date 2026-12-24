package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** UC-SUP-03 — sàn phân xử 4 phán quyết, mở lại, quyền (plan C8 D14, U06.03). */
class DisputeResolveIT extends RefundTestSupport {

    /** Đơn VNPay đã giao, khách khiếu nại sau khi shop từ chối → DISPUTED. */
    long disputed(One o, String type, int qty) throws Exception {
        long id = openRefund(o, type, qty);
        seller(o.vendor(), id, "reject", "{\"reason\":\"Không lỗi\"}").andExpect(status().isOk());
        me(o.buyer(), id, "escalate", null).andExpect(status().isOk());
        return id;
    }

    @Test
    void refundNowRefundsAndIsLogged() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VNPAY", 110_000, 1);
        long id = disputed(o, "REFUND_ONLY", 1);
        adminGet(staff, "/disputes?status=OPEN").andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.counts.OPEN").isNumber());
        admin(staff, "/disputes/" + id + "/resolve", "{\"outcome\":\"REFUND_NOW\"}").andExpect(status().isUnprocessableEntity());
        admin(staff, "/disputes/" + id + "/resolve", "{\"outcome\":\"REFUND_NOW\",\"verdict\":\"Ảnh cho thấy hàng vỡ\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("REFUNDED"))
                .andExpect(jsonPath("$.data.refund.status").value("SUCCESS"))
                .andExpect(jsonPath("$.data.refund.gateway").value("VNPAY"));
        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
        assertThat(orderStatus(o.orderId())).isEqualTo("REFUNDED");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM system_logs WHERE action_type = 'DISPUTE_RESOLVED' "
                + "AND reference_id = ?", Integer.class, String.valueOf(id))).isEqualTo(1);
        admin(staff, "/disputes/" + id + "/reopen", null).andExpect(status().isConflict());
    }

    @Test
    void denyCompletesOrderAndCannotBeReopened() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VNPAY", 111_000, 1);
        long id = disputed(o, "REFUND_ONLY", 1);
        admin(staff, "/disputes/" + id + "/resolve", "{\"outcome\":\"DENY\",\"verdict\":\"Hàng nguyên vẹn\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("DENIED"));
        assertThat(orderStatus(o.orderId())).isEqualTo("COMPLETED");
        assertClosure(o, id, "PLATFORM_DENIED", "PLATFORM", "Hàng nguyên vẹn");
        assertThat(escrowStatus(o.orderId())).isEqualTo("HELD");
        admin(staff, "/disputes/" + id + "/reopen", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GNE-SUP-4093"));
    }

    @Test
    void carrierFaultRefundsCustomerAndStillPaysTheShop() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VNPAY", 112_000, 1);
        long id = disputed(o, "REFUND_ONLY", 1);
        BigDecimal before = wallet(o.vendor());
        admin(staff, "/disputes/" + id + "/resolve", "{\"outcome\":\"CARRIER_FAULT\",\"verdict\":\"Vỡ do hãng\"}")
                .andExpect(status().isOk());
        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
        assertThat(orderStatus(o.orderId())).isEqualTo("REFUNDED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("RELEASED");
        assertThat(wallet(o.vendor())).isGreaterThan(before);
        long cash = ((BigDecimal) rr(id).get("refund_amount")).longValue();
        assertThat(ledger("TRRF" + id, "CARRIER_CLAIM_RECEIVABLE", false)).isEqualTo(cash);
        assertLedgerBalanced("TRRF" + id);
    }

    @Test
    void returnThenRefundCanBeReopenedBeforePickup() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VNPAY", 113_000, 1);
        long id = disputed(o, "RETURN_AND_REFUND", 1);
        admin(staff, "/disputes/" + id + "/resolve", "{\"outcome\":\"RETURN_THEN_REFUND\",\"verdict\":\"Trả hàng\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("AWAITING_RETURN"));
        assertThat(orderStatus(o.orderId())).isEqualTo("RETURN_APPROVED");
        admin(staff, "/disputes/" + id + "/reopen", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OPEN"));
        admin(staff, "/disputes/" + id + "/resolve", "{\"outcome\":\"DENY\",\"verdict\":\"Xem lại: shop đúng\"}")
                .andExpect(status().isOk());
        assertThat(orderStatus(o.orderId())).isEqualTo("COMPLETED");   // RETURN_APPROVED → COMPLETED
    }

    @Test
    void refundOnlyRequestCannotBeForcedToReturnAndPermissionIsRequired() throws Exception {
        One o = deliveredOrder("VNPAY", 114_000, 1);
        long id = disputed(o, "REFUND_ONLY", 1);
        admin(staffToken("VIEW_DASHBOARD"), "/disputes/" + id + "/resolve",
                "{\"outcome\":\"REFUND_NOW\",\"verdict\":\"x\"}").andExpect(status().isForbidden());
        admin(staffToken("HANDLE_DISPUTE"), "/disputes/" + id + "/resolve",
                "{\"outcome\":\"RETURN_THEN_REFUND\",\"verdict\":\"x\"}").andExpect(status().isConflict());
        assertThat(rrStatus(id)).isEqualTo("DISPUTED");
    }
}
