package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

/** UC-ORD-10 b4 — hủy đơn VNPay đã trả → hoàn tự động qua yêu cầu hệ thống (plan C8 D17, U05.05). */
class CancellationRefundIT extends RefundTestSupport {

    @Test
    void cancellingAPaidOrderRefundsEverythingOnceWithoutTouchingStatusOrPoints() throws Exception {
        One o = paidVnpay(210_000);
        int stock = stockOf(o.variantId());
        cancel(o.buyer(), o.orderId(), "CHANGE_OF_MIND", null).andExpect(status().isOk());

        Map<String, Object> r = jdbc.queryForMap("SELECT * FROM refund_requests WHERE order_id = ?", o.orderId());
        long id = ((Number) r.get("id")).longValue();
        assertThat(r.get("system_generated")).isEqualTo(true);
        assertThat(r.get("status")).isEqualTo("REFUNDED");
        assertThat(paymentRefund(id).get("status")).isEqualTo("SUCCESS");
        assertThat(orderStatus(o.orderId())).isEqualTo("CANCELLED");
        assertThat(refunded(o.orderId())).isEqualTo(grandTotal(o.orderId()));
        assertThat(jdbc.queryForObject("SELECT payment_status FROM orders WHERE id = ?", String.class, o.orderId()))
                .isEqualTo("REFUNDED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("REFUNDED");
        assertThat(stockOf(o.variantId())).isEqualTo(stock + 1);   // C5 trả kho một lần, C8 không trả thêm
        assertLedgerBalanced("TRRF" + id);
        // yêu cầu hệ thống không hiện ở Seller; khách thấy trong danh sách
        mvc.perform(get("/api/v1/seller/refund-requests").header(HttpHeaders.AUTHORIZATION, vendorAuth(o.vendor())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(0));
        mvc.perform(get("/api/v1/me/refund-requests").header(HttpHeaders.AUTHORIZATION, auth(o.buyer())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].status").value("REFUNDED"));
    }
}
