package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

/** UC-SUP-03 — phong tỏa / gỡ phong tỏa ký quỹ (plan C8 D13, U06.03). */
class EscrowFreezeIT extends RefundTestSupport {

    long escrowId(long orderId) {
        return ((Number) escrow(orderId).get("id")).longValue();
    }

    @Test
    void freezeRemembersStatusAndBlocksRefundUntilUnfrozen() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VNPAY", 130_000, 1);
        long escrow = escrowId(o.orderId());
        admin(staff, "/escrows/" + escrow + "/freeze", "{\"reason\":\"\"}").andExpect(status().isUnprocessableEntity());
        admin(staff, "/escrows/" + escrow + "/freeze", "{\"reason\":\"Nghi gian lận\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("FROZEN"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM system_logs WHERE action_type = 'ESCROW_FROZEN' "
                + "AND reference_id = ?", Integer.class, String.valueOf(escrow))).isEqualTo(1);

        long id = openRefund(o, "REFUND_ONLY", 1);                 // phong tỏa: nhớ DISPUTED
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
        assertThat(rrStatus(id)).isEqualTo("APPROVED");             // chưa hoàn vì ký quỹ đang phong tỏa
        assertThat(paymentRefund(id)).isNull();

        admin(staff, "/escrows/" + escrow + "/unfreeze", null).andExpect(status().isOk());
        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("REFUNDED");
    }

    @Test
    void unfreezeReturnsToHeldAndClosedEscrowCannotBeFrozen() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VNPAY", 131_000, 1);
        long escrow = escrowId(o.orderId());
        admin(staff, "/escrows/" + escrow + "/freeze", "{\"reason\":\"Kiểm tra\"}").andExpect(status().isOk());
        admin(staff, "/escrows/" + escrow + "/unfreeze", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("HELD"));
        confirmReceipt(o.buyer(), o.orderId()).andExpect(status().isOk());   // giải ngân ngay
        assertThat(escrowStatus(o.orderId())).isEqualTo("RELEASED");
        admin(staff, "/escrows/" + escrow + "/freeze", "{\"reason\":\"Muộn\"}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GNE-PAY-4093"));
    }
}
