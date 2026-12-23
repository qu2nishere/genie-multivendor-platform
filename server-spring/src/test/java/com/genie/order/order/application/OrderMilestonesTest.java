package com.genie.order.order.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Mốc của đơn cho dòng thời gian — plan 2026-11-30 C5 Q5. */
class OrderMilestonesTest {

    static final OffsetDateTime T = OffsetDateTime.parse("2026-11-20T08:00:00+07:00");

    @Test
    void onlineOrderHasEveryReachedMilestoneNewestFirst() {
        var list = OrderMilestones.of(new OrderMilestones.Times(T, false, T.plusMinutes(2), T.plusHours(3), T.plusHours(20),
                T.plusDays(2), T.plusDays(3), T.plusDays(3), null));
        assertThat(list).extracting(BuyerOrderViews.Event::status).containsExactly("COMPLETED", "CUSTOMER_CONFIRMED",
                "DELIVERED", "READY_FOR_PICKUP", "CONFIRMED", "PAID", "PLACED");
        assertThat(list).allMatch(e -> "ORDER".equals(e.source()) && e.description() == null);
    }

    @Test
    void codSkipsPaidAndMissingMilestonesAreDropped() {
        var list = OrderMilestones.of(new OrderMilestones.Times(T, true, T.plusDays(2), null, null, T.plusDays(2), null,
                null, null));
        assertThat(list).extracting(BuyerOrderViews.Event::status).containsExactly("DELIVERED", "PLACED");
    }

    @Test
    void cancelledOrder() {
        var list = OrderMilestones.of(new OrderMilestones.Times(T, false, null, null, null, null, null, null,
                T.plusMinutes(5)));
        assertThat(list).extracting(BuyerOrderViews.Event::status).containsExactly("CANCELLED", "PLACED");
    }

    @Test
    void mergeKeepsCarrierEventsFirstOnTies() {
        var carrier = List.of(new BuyerOrderViews.Event("DELIVERED", "CARRIER", "Giao thành công", "Q.1", T.plusDays(2)),
                new BuyerOrderViews.Event("PICKED_UP", "CARRIER", "Đã lấy hàng", null, T.plusDays(1)));
        var mine = OrderMilestones.of(new OrderMilestones.Times(T, false, T.plusMinutes(1), null, null, T.plusDays(2), null,
                null, null));
        var merged = OrderMilestones.merge(carrier, mine);
        assertThat(merged).extracting(e -> e.source() + ":" + e.status()).containsExactly("CARRIER:DELIVERED",
                "CARRIER:PICKED_UP", "ORDER:PAID", "ORDER:PLACED");   // mốc DELIVERED của đơn gộp vào sự kiện hãng (L08.04)
    }
}
