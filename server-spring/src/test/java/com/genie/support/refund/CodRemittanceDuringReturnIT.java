package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.support.OrderTestData;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** Đơn COD đang trả hàng vẫn đối soát được; hoàn tiền mở sau khi tiền về (plan C8 D11, D23, U02.05). */
class CodRemittanceDuringReturnIT extends RefundTestSupport {

    /** Phiên đối soát chỉ có một đơn (thay webhook SePay của hãng) rồi Staff xác nhận bảng kê qua API C4. */
    void remit(long orderId) throws Exception {
        long total = grandTotal(orderId);
        String code = "COD-" + orderId + "-" + System.nanoTime();
        Long id = jdbc.queryForObject("""
                INSERT INTO cod_remittances (remittance_code, carrier_type, received_amount, bank_reference, received_at,
                                             status, created_at)
                VALUES (?, 'GHN', ?, ?, now(), 'WAITING', now()) RETURNING id""", Long.class, code, total, code);
        String body = "{\"statement_file_name\":\"bang-ke.csv\",\"lines\":[{\"tracking_code\":\"GHN" + orderId
                + "\",\"amount\":" + total + ",\"fee\":0}]}";
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/admin/cod-remittances/" + id + "/confirm")
                        .header(HttpHeaders.AUTHORIZATION, staffToken("PROCESS_PAYOUT"))
                        .header("Idempotency-Key", OrderTestData.key()).contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
    }

    @Test
    void approvedRefundWaitsForCodMoneyThenOpensManualTransfer() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("COD", 170_000, 1);
        long id = openRefund(o, "REFUND_ONLY", 1);
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
        assertThat(rrStatus(id)).isEqualTo("APPROVED");
        assertThat(paymentRefund(id)).isNull();
        adminGet(staff, "/disputes/" + id).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.refund.manual_transfer.awaiting_cod_remittance").value(true));

        remit(o.orderId());   // trước C8: lượt đối soát vỡ vì ký quỹ DISPUTED / đơn không còn DELIVERED

        assertThat(orderStatus(o.orderId())).isEqualTo("RETURN_APPROVED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("DISPUTED");
        assertThat(jdbc.queryForObject("SELECT funded_at IS NOT NULL FROM orders WHERE id = ?", Boolean.class,
                o.orderId())).isTrue();
        assertThat(paymentRefund(id).get("method")).isEqualTo("MANUAL_TRANSFER");
        assertThat(paymentRefund(id).get("payment_transaction_id")).isNull();

        long pr = ((Number) paymentRefund(id).get("id")).longValue();
        admin(staff, "/refunds/" + pr + "/mark-transferred", null).andExpect(status().isOk());
        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
        assertThat(orderStatus(o.orderId())).isEqualTo("REFUNDED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("REFUNDED");
        assertLedgerBalanced("TRRF" + id);
    }

    @Test
    void rejectedReturnOnUnremittedCodIsFundedLaterAndPaidOutNormally() throws Exception {
        One o = deliveredOrder("COD", 171_000, 1);
        long id = openRefund(o, "REFUND_ONLY", 1);
        seller(o.vendor(), id, "reject", "{\"reason\":\"Không lỗi\"}").andExpect(status().isOk());
        me(o.buyer(), id, "accept-rejection", null).andExpect(status().isOk());
        assertThat(orderStatus(o.orderId())).isEqualTo("COMPLETED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("PENDING_FUNDING");

        remit(o.orderId());

        assertThat(escrowStatus(o.orderId())).isEqualTo("HELD");
        assertThat(orderStatus(o.orderId())).isEqualTo("COMPLETED");
    }
}
