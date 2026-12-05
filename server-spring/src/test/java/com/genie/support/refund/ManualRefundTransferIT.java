package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

/** UC-SUP-04 — đơn VietQR hoàn bằng chuyển khoản tay TRRF{id}, SePay xác nhận / Staff xác nhận (plan C8 D9, D11). */
class ManualRefundTransferIT extends RefundTestSupport {

    @Test
    void sepayOutgoingTransferWithExactAmountCompletesTheRefund() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VIETQR", 160_000, 1);
        long id = openRefund(o, "REFUND_ONLY", 1);
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
        assertThat(paymentRefund(id).get("method")).isEqualTo("MANUAL_TRANSFER");
        assertThat(paymentRefund(id).get("status")).isEqualTo("PENDING");
        assertThat(paymentRefund(id).get("payment_transaction_id")).isNotNull();
        adminGet(staff, "/disputes/" + id).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.refund.manual_transfer.transfer_content").value("TRRF" + id))
                .andExpect(jsonPath("$.data.refund.manual_transfer.account_number").value("0071000006712"))
                .andExpect(jsonPath("$.data.refund.manual_transfer.to_account")
                        .value("Vietcombank ••6712 · TRAN THI MAI"));

        long amount = ((java.math.BigDecimal) rr(id).get("refund_amount")).longValue();
        sepay("out", amount - 1000, "MB chuyen tien TRRF" + id).andExpect(status().isOk());
        assertThat(rrStatus(id)).isEqualTo("APPROVED");             // lệch tiền → không tự hoàn tất
        sepay("out", amount, "MB chuyen tien TRRF" + id).andExpect(status().isOk());
        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
        assertThat(paymentRefund(id).get("bank_reference")).isNotNull();
        assertThat(orderStatus(o.orderId())).isEqualTo("REFUNDED");
        assertThat(ledger("TRRF" + id, "BANK", true)).isEqualTo(amount);
        assertLedgerBalanced("TRRF" + id);
    }

    @Test
    void staffCanMarkTheTransferByHand() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VIETQR", 161_000, 1);
        long id = openRefund(o, "REFUND_ONLY", 1);
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
        long pr = ((Number) paymentRefund(id).get("id")).longValue();
        admin(staff, "/refunds/" + pr + "/mark-transferred", "{\"bank_reference\":\"FT26170123456\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("SUCCESS"));
        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
        assertThat(paymentRefund(id).get("bank_reference")).isEqualTo("FT26170123456");
        admin(staff, "/refunds/" + pr + "/mark-transferred", null).andExpect(status().isOk());   // gọi lại: giữ nguyên
    }
}
