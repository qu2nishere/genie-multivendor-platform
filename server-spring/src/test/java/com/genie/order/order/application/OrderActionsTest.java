package com.genie.order.order.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Bảng luật allowed_actions — plan 2026-11-30 C5 mục 3.2 (web mock chép đúng bảng này). */
class OrderActionsTest {

    static final OffsetDateTime NOW = OffsetDateTime.parse("2026-11-30T10:00:00+07:00");

    static OrderActions.Facts f(String status, String method) {
        return new OrderActions.Facts(status, method, null, null, false, false, false, false);
    }

    static List<String> of(OrderActions.Facts f) {
        return OrderActions.of(f, NOW);
    }

    @Test
    void pendingPayment() {
        assertThat(of(f("PENDING_PAYMENT", "VNPAY"))).containsExactly("PAY", "CANCEL");
        assertThat(of(f("PENDING_PAYMENT", "COD"))).containsExactly("TRACK", "CHAT", "CANCEL");
    }

    @Test
    void cancellableUntilShipmentExists() {
        for (String s : List.of("PAID", "CONFIRMED", "PREPARING")) {
            assertThat(of(f(s, "VNPAY"))).containsExactly("TRACK", "CHAT", "CANCEL");
            assertThat(of(new OrderActions.Facts(s, "VIETQR", null, null, false, true, false, false)))
                    .containsExactly("TRACK", "CHAT");
        }
        assertThat(of(new OrderActions.Facts("PENDING_PAYMENT", "COD", null, null, false, true, false, false)))
                .containsExactly("TRACK", "CHAT");
    }

    @Test
    void returnedToShopAwaitingAction() {
        assertThat(of(f("RETURNED_AWAITING_ACTION", "VNPAY"))).containsExactly("REFUND_RETURNED", "TRACK", "CHAT");
        assertThat(of(f("RETURNED_AWAITING_ACTION", "COD"))).containsExactly("REFUND_RETURNED", "TRACK", "CHAT");
    }

    @Test
    void inTransit() {
        for (String s : List.of("READY_FOR_PICKUP", "DELIVERING", "DELIVERY_FAILED")) {
            assertThat(of(f(s, "VNPAY"))).containsExactly("TRACK", "CHAT");
        }
    }

    @Test
    void deliveredWithinAndAfterReturnWindow() {
        OffsetDateTime twoDays = NOW.minusDays(2);
        OffsetDateTime eightDays = NOW.minusDays(8);
        assertThat(of(new OrderActions.Facts("DELIVERED", "VNPAY", twoDays, null, false, true, false, false)))
                .containsExactly("CONFIRM_RECEIPT", "REQUEST_RETURN", "TRACK", "CHAT");
        assertThat(of(new OrderActions.Facts("DELIVERED", "VNPAY", eightDays, null, false, true, false, false)))
                .containsExactly("CONFIRM_RECEIPT", "TRACK", "CHAT");
        // COD đã xác nhận, chờ đối soát
        assertThat(of(new OrderActions.Facts("DELIVERED", "COD", twoDays, NOW.minusDays(1), false, true, false, false)))
                .containsExactly("REVIEW", "REQUEST_RETURN", "TRACK", "CHAT");
        assertThat(of(new OrderActions.Facts("PAID", "COD", eightDays, NOW.minusDays(1), false, true, false, false)))
                .containsExactly("REVIEW", "TRACK", "CHAT");
        // đã đánh giá, hoặc đang có yêu cầu trả hàng → không còn nút
        assertThat(of(new OrderActions.Facts("DELIVERED", "COD", twoDays, NOW.minusDays(1), true, true, false, false)))
                .containsExactly("REQUEST_RETURN", "TRACK", "CHAT");
        assertThat(of(new OrderActions.Facts("DELIVERED", "COD", twoDays, NOW.minusDays(1), false, true, true, true)))
                .containsExactly("VIEW_RETURN", "TRACK", "CHAT");
        // COD đã đối soát (PAID + delivered_at)
        assertThat(of(new OrderActions.Facts("PAID", "COD", twoDays, null, false, true, false, false)))
                .containsExactly("CONFIRM_RECEIPT", "REQUEST_RETURN", "TRACK", "CHAT");
        // có yêu cầu trả hàng đang mở
        assertThat(of(new OrderActions.Facts("DELIVERED", "VNPAY", twoDays, null, false, true, true, true)))
                .containsExactly("VIEW_RETURN", "TRACK", "CHAT");
    }

    @Test
    void returnWindowBoundary() {
        assertThat(OrderActions.returnWindowClosed(null, NOW)).isFalse();
        assertThat(OrderActions.returnWindowClosed(NOW.minusDays(7).plusSeconds(1), NOW)).isFalse();
        assertThat(OrderActions.returnWindowClosed(NOW.minusDays(7), NOW)).isTrue();
    }

    @Test
    void completedReturnsAndClosed() {
        assertThat(of(f("COMPLETED", "VNPAY"))).containsExactly("REVIEW", "BUY_AGAIN", "CHAT");
        assertThat(of(new OrderActions.Facts("COMPLETED", "VNPAY", NOW, null, true, true, false, false)))
                .containsExactly("BUY_AGAIN", "CHAT");
        assertThat(of(new OrderActions.Facts("RETURN_REQUESTED", "VNPAY", NOW, null, false, true, true, true)))
                .containsExactly("VIEW_RETURN", "CHAT");
        assertThat(of(f("RETURNING", "COD"))).containsExactly("TRACK", "CHAT");
        for (String s : List.of("REFUNDED", "CANCELLED", "CANCELLED_BY_VENDOR", "AUTO_CANCELLED")) {
            assertThat(of(f(s, "VNPAY"))).containsExactly("BUY_AGAIN", "CHAT");
        }
    }
}
