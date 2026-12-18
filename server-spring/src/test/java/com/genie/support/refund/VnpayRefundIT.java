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
}
