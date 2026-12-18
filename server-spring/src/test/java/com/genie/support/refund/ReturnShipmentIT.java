package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

/** UC-SUP-02 phương án trả hàng — vận đơn chiều về + webhook (plan C8 D7, U04.05). */
class ReturnShipmentIT extends RefundTestSupport {

    @Test
    void returnWaybillThenPickupAndDeliveryRefundAndRestock() throws Exception {
        One o = deliveredOrder("VNPAY", 120_000, 2);
        long id = openRefund(o, "RETURN_AND_REFUND", 2);
        int stock = stockOf(o.variantId());

        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_WITH_RETURN\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("AWAITING_RETURN_SHIPMENT"))
                .andExpect(jsonPath("$.data.deadline_at").isNotEmpty());
        assertThat(orderStatus(o.orderId())).isEqualTo("RETURN_APPROVED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("DISPUTED");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM shipment_trackings WHERE refund_request_id = ? "
                + "AND direction = 'RETURN' AND carrier_type = 'GHN'", Integer.class, id)).isEqualTo(1);

        returnShipmentEvent(o.orderId(), id, "PICKED_UP");
        assertThat(rr(id).get("return_shipped_at")).isNotNull();
        assertThat(rrStatus(id)).isEqualTo("AWAITING_RETURN_SHIPMENT");

        returnShipmentEvent(o.orderId(), id, "DELIVERED");
        assertThat(rrStatus(id)).isEqualTo("REFUNDED");
        assertThat(orderStatus(o.orderId())).isEqualTo("REFUNDED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("REFUNDED");
        assertThat(stockOf(o.variantId())).isEqualTo(stock + 2);
    }

    @Test
    void outboundEventsAndUnknownRequestsAreIgnored() throws Exception {
        One o = deliveredOrder("VNPAY", 50_000, 1);
        long id = openRefund(o, "RETURN_AND_REFUND", 1);
        returnShipmentEvent(o.orderId(), id, "DELIVERED");   // chưa duyệt → bỏ qua
        assertThat(rrStatus(id)).isEqualTo("REQUESTED");
    }

    @Test
    void shopConfirmsReceiptWhenWebhookNeverArrives() throws Exception {
        One o = deliveredOrder("VNPAY", 52_000, 1);
        long id = openRefund(o, "RETURN_AND_REFUND", 1);
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_WITH_RETURN\"}").andExpect(status().isOk());
        seller(o.vendor(), id, "confirm-return-received", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REFUNDED"));
        assertThat(orderStatus(o.orderId())).isEqualTo("REFUNDED");
    }
}
