package com.genie.order.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** UC-ORD-11 — khách xác nhận đã nhận hàng, giải ngân khi ký quỹ HELD (plan 2026-11-30 C5 Q12, mục 3.5). */
class ConfirmReceiptIT extends BuyerOrderTestSupport {

    @Test
    void deliveredOnlineOrderCompletesAndReleasesEscrowOnce() throws Exception {
        One o = paidVnpay(400_000);
        delivered(o.orderId(), now().minusDays(1));
        BigDecimal net = jdbc.queryForObject("SELECT net_amount FROM escrow_ledgers WHERE order_id = ?", BigDecimal.class,
                o.orderId());
        BigDecimal start = wallet(o.vendor());

        confirmReceipt(o.buyer(), o.orderId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.escrow_released").value(true))
                .andExpect(jsonPath("$.data.completed_at").isNotEmpty());

        assertThat(orderStatus(o.orderId())).isEqualTo("COMPLETED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("RELEASED");
        assertThat(wallet(o.vendor())).isEqualByComparingTo(start.add(net));
        assertThat(jdbc.queryForObject("SELECT customer_confirmed_at IS NOT NULL FROM orders WHERE id = ?", Boolean.class,
                o.orderId())).isTrue();

        // bấm lại → kết quả cũ, ví không cộng lần hai
        confirmReceipt(o.buyer(), o.orderId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.escrow_released").value(true));
        assertThat(wallet(o.vendor())).isEqualByComparingTo(start.add(net));
        // số đã bán của sản phẩm tăng đúng 1 lần (đơn chỉ hoàn thành một lần)
        assertThat(jdbc.queryForObject("SELECT COALESCE(p.sold, 0) FROM products p JOIN product_variants v "
                + "ON v.product_id = p.id WHERE v.id = ?", Integer.class, o.variantId())).isEqualTo(1);
        orderDetail(o.buyer(), o.orderId()).andExpect(jsonPath("$.data.allowed_actions[0]").value("REVIEW"));
    }

    @Test
    void codNotYetRemittedOnlyRecordsTheConfirmation() throws Exception {
        One o = cod(200_000);
        delivered(o.orderId(), now().minusHours(3));
        BigDecimal start = wallet(o.vendor());

        confirmReceipt(o.buyer(), o.orderId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DELIVERED"))
                .andExpect(jsonPath("$.data.escrow_released").value(false))
                .andExpect(jsonPath("$.data.message").value("COD_AWAITING_REMITTANCE"));

        assertThat(orderStatus(o.orderId())).isEqualTo("DELIVERED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("PENDING_FUNDING");
        assertThat(wallet(o.vendor())).isEqualByComparingTo(start);
        orderDetail(o.buyer(), o.orderId()).andExpect(jsonPath("$.data.customer_confirmed_at").isNotEmpty());
    }

    @Test
    void codAlreadyRemittedCompletes() throws Exception {
        One o = cod(180_000);
        delivered(o.orderId(), now().minusDays(2));
        codRemitted(o.orderId());

        confirmReceipt(o.buyer(), o.orderId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.escrow_released").value(true));
        assertThat(escrowStatus(o.orderId())).isEqualTo("RELEASED");
    }

    @Test
    void notDeliveredOrOpenReturnIsRejected() throws Exception {
        One o = paidVnpay(100_000);
        setStatus(o.orderId(), "PREPARING");
        confirmReceipt(o.buyer(), o.orderId()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GNE-ORD-4095"));

        delivered(o.orderId(), now().minusDays(1));
        refundRequest(o.orderId(), o.buyer(), "REQUESTED");
        confirmReceipt(o.buyer(), o.orderId()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.details.hint").value("RETURN_IN_PROGRESS"));
        assertThat(orderStatus(o.orderId())).isEqualTo("DELIVERED");

        confirmReceipt(buyer(), o.orderId()).andExpect(status().isNotFound());
    }
}
