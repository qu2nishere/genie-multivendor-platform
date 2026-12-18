package com.genie.order.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import org.junit.jupiter.api.Test;

/** UC-ORD-10 — khách hủy một đơn / cả nhóm đơn (plan 2026-11-30 C5 Q7–Q10, mục 3.5). */
class BuyerCancelOrderIT extends BuyerOrderTestSupport {

    @Test
    void codOrderWaitingForShopIsCancelledWithStockBackAndEscrowClosed() throws Exception {
        One o = cod(120_000);
        int stockBefore = data.stock(o.variantId());   // COD đã chốt bán lúc đặt

        cancel(o.buyer(), o.orderId(), "CHANGE_ADDRESS", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.refund_initiated").value(false))
                .andExpect(jsonPath("$.data.cancelled_order_ids[0]").value(o.orderId()));

        Map<String, Object> row = jdbc.queryForMap("SELECT status, cancel_reason, cancelled_by, cancelled_at FROM orders "
                + "WHERE id = ?", o.orderId());
        assertThat(row.get("status")).isEqualTo("CANCELLED");
        assertThat(row.get("cancel_reason")).isEqualTo("CHANGE_ADDRESS");
        assertThat(row.get("cancelled_by")).isEqualTo("CUSTOMER");
        assertThat(row.get("cancelled_at")).isNotNull();
        assertThat(data.stock(o.variantId())).isEqualTo(stockBefore + 1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM stock_reservations WHERE order_id = ? AND status = 'RELEASED'",
                Integer.class, o.orderId())).isEqualTo(1);
        assertThat(escrowStatus(o.orderId())).isEqualTo("REFUNDED");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM system_logs WHERE action_type = 'ORDER_STATUS_CHANGED' AND "
                + "reference_id = ? AND details::text LIKE '%CUSTOMER%'", Integer.class, String.valueOf(o.orderId())))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE channel = 'IN_APP' AND user_id = ? AND title LIKE 'Khách đã hủy đơn%'",
                Integer.class, o.vendor())).isEqualTo(1);

        // hủy lần hai → 409 ALREADY_CANCELLED, không trả hàng lần nữa
        cancel(o.buyer(), o.orderId(), "CHANGE_OF_MIND", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GNE-ORD-4092"))
                .andExpect(jsonPath("$.details.hint").value("ALREADY_CANCELLED"));
        assertThat(data.stock(o.variantId())).isEqualTo(stockBefore + 1);
    }

    @Test
    void paidOnlineOrderIsCancelledAndHandedToRefund() throws Exception {
        One o = paidVnpay(300_000);
        int stockBefore = data.stock(o.variantId());

        cancel(o.buyer(), o.orderId(), "FOUND_BETTER_PRICE", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.refund_initiated").value(true));

        assertThat(orderStatus(o.orderId())).isEqualTo("CANCELLED");
        assertThat(data.stock(o.variantId())).isEqualTo(stockBefore + 1);
        // C8 D17 cài CancellationRefunds thật: yêu cầu hệ thống + hoàn VNPay sau commit → ký quỹ REFUNDED
        assertThat(escrowStatus(o.orderId())).isEqualTo("REFUNDED");
        assertThat(jdbc.queryForObject("SELECT status FROM refund_requests WHERE order_id = ? AND system_generated",
                String.class, o.orderId())).isEqualTo("REFUNDED");
    }

    @Test
    void preparingOrderWithShipmentCannotBeCancelled() throws Exception {
        One o = paidVnpay(150_000);
        setStatus(o.orderId(), "PREPARING");
        shipment(o.orderId(), now());

        cancel(o.buyer(), o.orderId(), "CHANGE_OF_MIND", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.details.hint").value("RETURN_AFTER_DELIVERY"));
        setStatus(o.orderId(), "DELIVERING");
        cancel(o.buyer(), o.orderId(), "CHANGE_OF_MIND", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.details.hint").value("RETURN_AFTER_DELIVERY"));
        assertThat(orderStatus(o.orderId())).isEqualTo("DELIVERING");
    }

    @Test
    void validationAndOwnership() throws Exception {
        One o = cod(90_000);
        cancel(o.buyer(), o.orderId(), "OTHER", null).andExpect(status().isUnprocessableEntity());
        cancel(o.buyer(), o.orderId(), "BAD_CODE", null).andExpect(status().isUnprocessableEntity());
        cancel(buyer(), o.orderId(), "CHANGE_OF_MIND", null).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("GNE-ORD-4041"));
        cancel(o.buyer(), o.orderId(), "OTHER", "Đặt nhầm").andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT cancel_note FROM orders WHERE id = ?", String.class, o.orderId()))
                .isEqualTo("Đặt nhầm");
    }

    @Test
    void unpaidOnlineOrderIsCancelledThroughItsSession() throws Exception {
        // phiên 2 đơn → hủy một đơn bị chặn, phải hủy cả nhóm
        Placed two = placeTwoShops("VNPAY");
        long first = jdbc.queryForObject("SELECT min(id) FROM orders WHERE checkout_session_id = ?", Long.class,
                two.sessionId());
        cancel(two.buyer(), first, "CHANGE_OF_MIND", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.details.hint").value("CANCEL_SESSION"));
        int reservedA = data.reserved(two.a().variantId());

        cancelSession(two.buyer(), two.sessionId(), "CHANGE_OF_MIND").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cancelled_order_ids.length()").value(2));

        assertThat(jdbc.queryForList("SELECT status FROM orders WHERE checkout_session_id = ?", String.class,
                two.sessionId())).containsOnly("CANCELLED");
        assertThat(jdbc.queryForList("SELECT payment_status FROM orders WHERE checkout_session_id = ?", String.class,
                two.sessionId())).containsOnly("CANCELLED");
        assertThat(jdbc.queryForObject("SELECT status FROM checkout_sessions WHERE id = ?", String.class, two.sessionId()))
                .isEqualTo("CANCELLED");
        assertThat(data.reserved(two.a().variantId())).isEqualTo(reservedA - 2);
        assertThat(jdbc.queryForList("SELECT s.status FROM stock_reservations s JOIN orders o ON o.id = s.order_id "
                + "WHERE o.checkout_session_id = ?", String.class, two.sessionId())).containsOnly("RELEASED");

        // gọi lại → phiên không còn chờ
        cancelSession(two.buyer(), two.sessionId(), "CHANGE_OF_MIND").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GNE-PAY-4094"));
        // tiền tới muộn sau khi hủy → nhánh LATE của C3, đơn giữ nguyên CANCELLED
        ipn(vnpayCallback(latestCode(two.sessionId()), two.amount(), true));
        assertThat(jdbc.queryForList("SELECT status FROM orders WHERE checkout_session_id = ?", String.class,
                two.sessionId())).containsOnly("CANCELLED");
    }

    @Test
    void singleOrderSessionIsCancelledFromTheOrder() throws Exception {
        One o = pendingVnpay(70_000);
        cancel(o.buyer(), o.orderId(), "CHANGE_OF_MIND", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cancelled_order_ids[0]").value(o.orderId()));
        assertThat(jdbc.queryForObject("SELECT status FROM checkout_sessions WHERE id = ?", String.class, o.sessionId()))
                .isEqualTo("CANCELLED");
        cancelSession(buyer(), o.sessionId(), "CHANGE_OF_MIND").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("GNE-PAY-4041"));
    }

    @Test
    void paidSessionCannotBeCancelledAsAGroup() throws Exception {
        One o = paidVnpay(60_000);
        cancelSession(o.buyer(), o.sessionId(), "CHANGE_OF_MIND").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GNE-PAY-4094"));
    }
}
