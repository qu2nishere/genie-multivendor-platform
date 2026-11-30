package com.genie.order.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

/** UC-ORD-09 — đơn mua: tab, đếm, cursor, chi tiết + hành trình, quyền (plan 2026-11-30 C5 mục 3.5). */
class BuyerOrderIT extends BuyerOrderTestSupport {

    @Test
    void listCountsFiltersAndPagesTheBuyersOrders() throws Exception {
        long u = buyer();
        long addr = data.address(u, 79, "26740", true);
        One codWaiting = orderFor(u, addr, "COD", 100_000);
        One shipping = orderFor(u, addr, "VNPAY", 110_000);
        One received = orderFor(u, addr, "VNPAY", 120_000);
        delivered(received.orderId(), now().minusDays(1));
        long otherBuyer = buyer();
        One other = orderFor(otherBuyer, data.address(otherBuyer, 79, "26740", true), "COD", 90_000);   // đơn của khách khác

        listOrders(u, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.summary.counts.TO_PAY").value(1))
                .andExpect(jsonPath("$.summary.counts.SHIPPING").value(1))
                .andExpect(jsonPath("$.summary.counts.TO_RECEIVE").value(1))
                .andExpect(jsonPath("$.summary.counts.COMPLETED").value(0))
                .andExpect(jsonPath("$.summary.counts.CANCELLED").value(0))
                .andExpect(jsonPath("$.data[0].id").value(received.orderId()))   // mới nhất trước
                .andExpect(jsonPath("$.data[0].allowed_actions[0]").value("CONFIRM_RECEIPT"))
                .andExpect(jsonPath("$.data[0].shop.name").isNotEmpty())
                .andExpect(jsonPath("$.data[0].items[0].variant_id").value(received.variantId()));

        listOrders(u, "status_group=SHIPPING").andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(shipping.orderId()))
                .andExpect(jsonPath("$.data[0].allowed_actions", contains("TRACK", "CHAT", "CANCEL")))
                .andExpect(jsonPath("$.summary.counts.TO_PAY").value(1));   // đếm luôn trên toàn bộ đơn
        listOrders(u, "status_group=TO_PAY").andExpect(jsonPath("$.data[0].id").value(codWaiting.orderId()));
        listOrders(u, "status_group=WRONG").andExpect(status().isUnprocessableEntity());
        listOrders(u, "cursor=@@@").andExpect(status().isUnprocessableEntity());

        // cursor: 3 trang, không trùng / sót
        Set<Long> seen = new HashSet<>();
        String cursor = null;
        for (int page = 0; page < 3; page++) {
            var r = listOrders(u, "limit=1" + (cursor == null ? "" : "&cursor=" + cursor)).andReturn();
            seen.add(Long.parseLong(json(r, "$.data[0].id")));
            cursor = page < 2 ? json(r, "$.pagination.next_cursor") : null;
            if (page == 2) {
                assertThat(json(r, "$.pagination.has_more")).isEqualTo("false");
            }
        }
        assertThat(seen).containsExactlyInAnyOrder(codWaiting.orderId(), shipping.orderId(), received.orderId());
        assertThat(seen).doesNotContain(other.orderId());
    }

    @Test
    void detailMergesCarrierEventsWithOrderMilestones() throws Exception {
        One o = paidVnpay(250_000);
        // created_at do CSDL đặt theo giờ thật — các mốc sau dựng tương đối với nó
        var created = jdbc.queryForObject("SELECT created_at FROM orders WHERE id = ?", java.time.OffsetDateTime.class,
                o.orderId());
        jdbc.update("UPDATE orders SET status = 'DELIVERING', confirmed_at = ?, ready_for_pickup_at = ? WHERE id = ?",
                created.plusHours(1), created.plusHours(2), o.orderId());
        shipment(o.orderId(), created.plusHours(3));

        orderDetail(o.buyer(), o.orderId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DELIVERING"))
                .andExpect(jsonPath("$.data.shipment.carrier").value("GHN"))
                .andExpect(jsonPath("$.data.shipment.tracking_code").value("GHN" + o.orderId()))
                .andExpect(jsonPath("$.data.shipment.events[0].source").value("CARRIER"))
                .andExpect(jsonPath("$.data.shipment.events[0].status").value("PICKED_UP"))
                .andExpect(jsonPath("$.data.shipment.events[1].status").value("READY_FOR_PICKUP"))
                .andExpect(jsonPath("$.data.shipment.events[1].source").value("ORDER"))
                .andExpect(jsonPath("$.data.shipment.events[2].status").value("CONFIRMED"))
                .andExpect(jsonPath("$.data.milestones.length()").value(4))
                .andExpect(jsonPath("$.data.milestones[0].status").value("READY_FOR_PICKUP"))
                .andExpect(jsonPath("$.data.items[0].paid_unit_price").value(250_000))
                .andExpect(jsonPath("$.data.shipping_address.recipient_name").isNotEmpty())
                .andExpect(jsonPath("$.data.money.grand_total").isNumber())
                .andExpect(jsonPath("$.data.return_window_closed").value(false))
                .andExpect(jsonPath("$.data.allowed_actions", contains("TRACK", "CHAT")));
    }

    @Test
    void ordersAreVisibleOnlyToTheirBuyer() throws Exception {
        One o = cod(80_000);
        orderDetail(buyer(), o.orderId()).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("GNE-ORD-4041"));
        orderDetail(o.buyer(), 999_999_999L).andExpect(status().isNotFound());
        long staff = staffUser();
        mvc.perform(get("/api/v1/me/orders").header(HttpHeaders.AUTHORIZATION, staffAuth(staff)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("GNE-ORD-4031"));
        mvc.perform(get("/api/v1/me/orders")).andExpect(status().isUnauthorized());
    }
}
