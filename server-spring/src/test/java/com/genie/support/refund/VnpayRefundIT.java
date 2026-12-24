package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.payment.vnpay.application.VnpayRefundGateway;
import com.genie.support.OrderTestData;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/** UC-SUP-04 — VNPay từ chối hoàn → FAILED, ký quỹ không giải ngân; thử lại / đồng bộ (plan C8 D10, N4, U05.05). */
class VnpayRefundIT extends RefundTestSupport {

    long paymentRefundId(long rrId) {
        return ((Number) paymentRefund(rrId).get("id")).longValue();
    }

    @Test
    void failedRefundKeepsEscrowLockedAndRetrySucceeds() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VNPAY", 140_000, 1);
        long id = openRefund(o, "REFUND_ONLY", 1);
        vnpayRefunds.willReturn(VnpayRefundGateway.Outcome.failed("94", "Trùng yêu cầu"));
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());

        assertThat(paymentRefund(id).get("status")).isEqualTo("FAILED");
        assertThat((String) paymentRefund(id).get("failure_reason")).startsWith("94");
        assertThat(rrStatus(id)).isEqualTo("APPROVED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("DISPUTED");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM admin_notifications WHERE title = 'Hoàn tiền VNPay thất bại'",
                Integer.class)).isGreaterThanOrEqualTo(1);

        long pr = paymentRefundId(id);
        vnpayRefunds.willReturn(null);
        String key = OrderTestData.key();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                        "/api/v1/admin/refunds/" + pr + "/retry").header(HttpHeaders.AUTHORIZATION, staff)
                        .header("Idempotency-Key", key).contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("SUCCESS"));
        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
        assertThat(((Number) paymentRefund(id).get("attempts")).intValue()).isEqualTo(2);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                        "/api/v1/admin/refunds/" + pr + "/retry").header(HttpHeaders.AUTHORIZATION, staff)
                        .header("Idempotency-Key", OrderTestData.key()))
                .andExpect(status().isConflict());   // đã thành công — khóa mới cũng không gọi cổng lần hai
        assertThat(vnpayRefunds.calls()).hasSize(2);
    }

    @Test
    void pendingRefundIsSettledBySync() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VNPAY", 141_000, 1);
        long id = openRefund(o, "REFUND_ONLY", 1);
        vnpayRefunds.willReturn(VnpayRefundGateway.Outcome.pending("05", "đang xử lý"));
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
        assertThat(paymentRefund(id).get("status")).isEqualTo("PENDING");
        long pr = paymentRefundId(id);
        admin(staff, "/refunds/" + pr + "/sync", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"));
        vnpayRefunds.queryReturns(VnpayRefundGateway.Outcome.success("VNP-RF-1"));
        admin(staff, "/refunds/" + pr + "/sync", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCESS"));
        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
    }

    private static final String CUSTOMER_BANK =
            "{\"bank_code\":\"VCB\",\"account_number\":\"0071000006712\",\"account_holder\":\"tran thi mai\"}";

    private long failed(One o) throws Exception {
        long id = openRefund(o, "REFUND_ONLY", 1);
        vnpayRefunds.willReturn(VnpayRefundGateway.Outcome.failed("02", "Số tiền không hợp lệ"));
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
        assertThat(paymentRefund(id).get("status")).isEqualTo("FAILED");
        return id;
    }

    /** VNPay từ chối số nhỏ → chuyển khoản tay TRRF{id}, tiền ra tính vào tài khoản ngân hàng chứ không phải VNPay. */
    @Test
    void rejectedRefundCanBeSwitchedToBankTransfer() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VNPAY", 142_000, 1);
        long id = failed(o);
        long pr = paymentRefundId(id);
        admin(staff, "/refunds/" + pr + "/switch-to-transfer", "{\"bank_code\":\"KHONG_CO\"}")
                .andExpect(status().isUnprocessableEntity());

        vnpayRefunds.queryReturns(VnpayRefundGateway.Outcome.failed("00", "Giao dich thanh cong"));
        admin(staff, "/refunds/" + pr + "/switch-to-transfer", CUSTOMER_BANK).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.manual_transfer.transfer_content").value("TRRF" + id));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM system_logs WHERE action_type = 'REFUND_SWITCHED_TO_TRANSFER' "
                + "AND reference_id = ?", Integer.class, String.valueOf(id))).isEqualTo(1);
        admin(staff, "/refunds/" + pr + "/switch-to-transfer", CUSTOMER_BANK).andExpect(status().isConflict());

        long amount = grandTotal(o.orderId());
        sepay("out", amount, "TRRF" + id).andExpect(status().isOk());
        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
        assertThat(ledger("TRRF" + id, "BANK", true)).isEqualTo(amount);
        assertThat(ledger("TRRF" + id, "GATEWAY_CLEARING", true)).isZero();
        assertThat(vnpayRefunds.calls()).hasSize(1);
        assertLedgerBalanced("TRRF" + id);
    }

    /** Chưa chắc VNPay đã hoàn hay chưa thì không cho chuyển tay; VNPay báo đã hoàn thì đóng luôn. */
    @Test
    void switchingNeverRisksPayingTwice() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VNPAY", 143_000, 1);
        long id = failed(o);
        String path = "/refunds/" + paymentRefundId(id) + "/switch-to-transfer";
        for (VnpayRefundGateway.Outcome unsure : java.util.List.of(VnpayRefundGateway.Outcome.pending("05", "đang xử lý"),
                VnpayRefundGateway.Outcome.failed("NETWORK", "x"), VnpayRefundGateway.Outcome.failed("97", "x"))) {
            vnpayRefunds.queryReturns(unsure);
            admin(staff, path, CUSTOMER_BANK).andExpect(status().isConflict());
        }
        assertThat(paymentRefund(id).get("method")).isEqualTo("VNPAY_API");
        vnpayRefunds.queryReturns(VnpayRefundGateway.Outcome.success("VNP-DONE-" + id));
        admin(staff, path, CUSTOMER_BANK).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("SUCCESS"));
        assertThat(paymentRefund(id).get("method")).isEqualTo("VNPAY_API");
        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
    }

    private static String withCheck(String note) {
        return CUSTOMER_BANK.replace("}", ",\"gateway_check\":\"" + note + "\"}");
    }

    /** API truy vấn của VNPay không dùng được: nhân viên tự kiểm trên cổng, ghi lại, rồi mới được chuyển tay. */
    @Test
    void staffCheckUnblocksTheTransferWhenTheGatewayCannotAnswer() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VNPAY", 144_000, 1);
        long id = failed(o);
        String path = "/refunds/" + paymentRefundId(id) + "/switch-to-transfer";
        vnpayRefunds.queryReturns(VnpayRefundGateway.Outcome.failed("99", "Lỗi khác"));
        admin(staff, path, CUSTOMER_BANK).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GNE-SUP-4094"));
        admin(staff, path, withCheck("ok")).andExpect(status().isUnprocessableEntity());
        String note = "Cổng VNPay ghi giao dịch chưa hoàn, xem lúc 10:30";
        admin(staff, path, withCheck(note)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.manual_transfer.transfer_content").value("TRRF" + id));
        assertThat(jdbc.queryForObject("SELECT CAST(details AS jsonb) ->> 'gateway_check' FROM system_logs WHERE action_type = "
                + "'REFUND_SWITCHED_TO_TRANSFER' AND reference_id = ?", String.class, String.valueOf(id))).isEqualTo(note);
    }

    /** Lời xác nhận của nhân viên không lấn át được câu trả lời của VNPay. */
    @Test
    void staffCheckNeverOverridesTheGatewayAnswer() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VNPAY", 145_000, 1);
        long id = failed(o);
        String path = "/refunds/" + paymentRefundId(id) + "/switch-to-transfer";
        String body = withCheck("Tôi thấy trên cổng là chưa hoàn");
        vnpayRefunds.queryReturns(VnpayRefundGateway.Outcome.pending("05", "đang xử lý"));
        admin(staff, path, body).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("GNE-SUP-4093"));
        vnpayRefunds.queryReturns(VnpayRefundGateway.Outcome.success("VNP-REAL-" + id));
        admin(staff, path, body).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("SUCCESS"));
        assertThat(paymentRefund(id).get("method")).isEqualTo("VNPAY_API");
        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
    }
}
