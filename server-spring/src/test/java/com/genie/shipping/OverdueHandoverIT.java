package com.genie.shipping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.common.domain.UserRole;
import com.genie.common.mail.MailTemplate;
import com.genie.order.order.application.OrderLifecycleService;
import com.genie.order.order.application.OverdueHandoverJob;
import com.genie.order.order.application.OverdueHandoverJob.HandoverStep;
import com.genie.payment.PaymentTestSupport;
import com.genie.support.OrderTestData.Sku;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Shop trễ bàn giao: nhắc, cảnh báo, tự hủy sau 7 ngày trễ (policy 10.7; plan 2026-12-24 SL07.10). Tua thời gian bằng cách lùi
 * mốc của đơn trong CSDL. Cùng thuộc tính với {@link SellerOrderFlowIT} để dùng chung ngữ cảnh Spring.
 */
@TestPropertySource(properties = {"GHN_WEBHOOK_SECRET=c4-test", "CARRIER_MODE=stub"})
class OverdueHandoverIT extends PaymentTestSupport {

    @Autowired OrderLifecycleService lifecycle;
    @Autowired OverdueHandoverJob job;

    private record Order(long id, long buyer, Sku sku) {
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS);
    }

    private Order cod() throws Exception {
        long buyer = buyer();
        long address = data.address(buyer, 79, "26740", true);
        long shop = data.shop();
        data.pickup(shop, 79, "26740");
        Sku sku = data.sku(shop, 100_000, 5);
        long session = Long.parseLong(json(place(buyer, address, "COD", addLine(buyer, sku.variantId(), 1))
                .andExpect(status().isCreated()).andReturn(), "$.data.id"));
        return new Order(orderOf(session, shop), buyer, sku);
    }

    private Order online(String method) throws Exception {
        Placed p = placeOneShop(method, 200_000);
        ipn(vnpayCallback(latestCode(p.sessionId()), p.amount(), true));
        return new Order(orderOf(p.sessionId(), p.a().vendorUserId()), p.buyer(), p.a());
    }

    private long orderOf(long session, long shop) {
        return jdbc.queryForObject("SELECT id FROM orders WHERE checkout_session_id = ? AND vendor_id = ?", Long.class,
                session, shop);
    }

    private ResultActions shop(Order o, String action, String body) throws Exception {
        var req = post("/api/v1/seller/orders/" + o.id() + action)
                .header("Authorization", "Bearer " + jwtService.issue(o.sku().vendorUserId(), UserRole.VENDOR, 1L).token())
                .header("Idempotency-Key", "h-" + o.id() + action).contentType("application/json");
        return mvc.perform(body == null ? req : req.content(body));
    }

    private void confirm(Order o) throws Exception {
        shop(o, "/confirm", null).andExpect(status().isOk());
    }

    private void due(Order o, OffsetDateTime at) {
        jdbc.update("UPDATE orders SET shipping_expected_at = ? WHERE id = ?", at, o.id());
    }

    private void warned(Order o, OffsetDateTime at) {
        jdbc.update("UPDATE orders SET handover_reminded_at = ?, handover_final_notice_at = ? WHERE id = ?", at, at, o.id());
    }

    private <T> T col(Order o, String column, Class<T> type) {
        return jdbc.queryForObject("SELECT " + column + " FROM orders WHERE id = ?", type, o.id());
    }

    private String state(Order o) {
        return col(o, "status", String.class);
    }

    private int inbox(long user, String title) {
        return jdbc.queryForObject("SELECT count(*) FROM notifications WHERE user_id = ? AND channel = 'IN_APP' AND title = ?",
                Integer.class, user, title);
    }

    private String refundReason(Order o) {
        return jdbc.queryForObject("SELECT reason FROM refund_requests WHERE order_id = ? AND system_generated",
                String.class, o.id());
    }

    private void assertAutoCancelled(Order o) {
        assertThat(state(o)).isEqualTo("CANCELLED_BY_VENDOR");
        assertThat(col(o, "cancelled_by", String.class)).isEqualTo("SYSTEM");
        assertThat(col(o, "cancel_reason", String.class)).isEqualTo("HANDOVER_TIMEOUT");
    }

    private void assertLedgerBalanced(Order o) {
        assertThat(jdbc.queryForObject("SELECT coalesce(sum(debit) - sum(credit), 0) FROM financial_ledger WHERE order_id = ?",
                java.math.BigDecimal.class, o.id())).isEqualByComparingTo("0");
    }

    @Test
    void remindsOnceThenWarnsThenCancelsExactlyOnTime() throws Exception {
        Order o = online("VNPAY");
        confirm(o);
        OffsetDateTime now = now();
        assertThat(ChronoUnit.HOURS.between(now, col(o, "shipping_expected_at", OffsetDateTime.class))).isBetween(47L, 48L);
        int stock = data.stock(o.sku().variantId());

        due(o, now.plusMinutes(1));
        assertThat(lifecycle.checkHandover(o.id(), now)).isEqualTo(HandoverStep.NONE);
        due(o, now);
        assertThat(lifecycle.checkHandover(o.id(), now)).isEqualTo(HandoverStep.REMINDED);
        assertThat(lifecycle.checkHandover(o.id(), now)).isEqualTo(HandoverStep.NONE);           // chạy lại không gửi trùng
        assertThat(inbox(o.buyer(), "Shop giao hàng trễ")).isEqualTo(1);
        assertThat(inbox(o.sku().vendorUserId(), "Đơn đã trễ hạn bàn giao")).isEqualTo(1);

        // hộp thư đi chống gửi trùng theo giờ thật: lùi thư đầu 6 ngày cho khớp thời điểm giả lập
        jdbc.update("UPDATE notifications SET created_at = created_at - INTERVAL '6 days' WHERE channel = 'EMAIL' "
                + "AND template_key = ? AND reference_id = ?", MailTemplate.ORDER_HANDOVER_LATE.name(), String.valueOf(o.id()));

        assertThat(lifecycle.checkHandover(o.id(), now.plusDays(6).minusMinutes(1))).isEqualTo(HandoverStep.NONE);
        assertThat(lifecycle.checkHandover(o.id(), now.plusDays(6))).isEqualTo(HandoverStep.WARNED);
        assertThat(inbox(o.buyer(), "Đơn hàng sắp tự hủy")).isEqualTo(1);

        assertThat(lifecycle.checkHandover(o.id(), now.plusDays(7).minusMinutes(1))).isEqualTo(HandoverStep.NONE);
        assertThat(state(o)).isEqualTo("CONFIRMED");
        assertThat(lifecycle.checkHandover(o.id(), now.plusDays(7))).isEqualTo(HandoverStep.CANCELLED);
        assertAutoCancelled(o);
        assertThat(data.stock(o.sku().variantId())).isEqualTo(stock + 1);
        assertThat(refundReason(o)).isEqualTo("ORDER_CANCELLED");
        assertThat(col(o, "refunded_amount", java.math.BigDecimal.class))
                .isEqualByComparingTo(col(o, "grand_total", java.math.BigDecimal.class));              // gồm cả phí ship
        assertLedgerBalanced(o);
        assertThat(inbox(o.buyer(), "Đơn hàng đã tự hủy")).isEqualTo(1);
        assertThat(lifecycle.checkHandover(o.id(), now.plusDays(8))).isEqualTo(HandoverStep.NONE);
        for (long user : List.of(o.buyer(), o.sku().vendorUserId())) {
            assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE user_id = ? AND channel = 'EMAIL' "
                    + "AND template_key = ?", Integer.class, user, MailTemplate.ORDER_HANDOVER_LATE.name())).isEqualTo(2);
        }
    }

    @Test
    void longDowntimeWarnsFirstAndWaitsAFullDay() throws Exception {
        Order o = cod();
        confirm(o);
        OffsetDateTime now = now();
        // đơn cũ tồn đọng: xác nhận trước khi có mốc hạn
        jdbc.update("UPDATE orders SET confirmed_at = ?, shipping_expected_at = NULL WHERE id = ?", now.minusDays(40), o.id());
        assertThat(lifecycle.checkHandover(o.id(), now)).isEqualTo(HandoverStep.WARNED);
        assertThat(lifecycle.checkHandover(o.id(), now.plusHours(23))).isEqualTo(HandoverStep.NONE);
        assertThat(state(o)).isEqualTo("CONFIRMED");
        assertThat(lifecycle.checkHandover(o.id(), now.plusHours(24))).isEqualTo(HandoverStep.CANCELLED);
        assertAutoCancelled(o);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refund_requests WHERE order_id = ?", Integer.class, o.id()))
                .isZero();
        assertThat(jdbc.queryForObject("SELECT status FROM escrow_ledgers WHERE order_id = ?", String.class, o.id()))
                .isEqualTo("REFUNDED");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM financial_ledger WHERE order_id = ?", Integer.class, o.id()))
                .isZero();
    }

    @Test
    void jobOnlyTouchesTheLateOrderOfASession() throws Exception {
        Placed p = placeTwoShops("COD");
        Order late = new Order(orderOf(p.sessionId(), p.a().vendorUserId()), p.buyer(), p.a());
        Order fine = new Order(orderOf(p.sessionId(), p.b().vendorUserId()), p.buyer(), p.b());
        confirm(late);
        confirm(fine);
        due(late, now().minusDays(8));
        warned(late, now().minusDays(2));
        assertThat(job.run().cancelled()).isGreaterThanOrEqualTo(1);
        assertAutoCancelled(late);
        assertThat(state(fine)).isEqualTo("CONFIRMED");
        assertThat(col(fine, "handover_reminded_at", OffsetDateTime.class)).isNull();
    }

    @Test
    void preparingRestartsTheClockAndPreOrderItemsGetMoreTime() throws Exception {
        Order o = cod();
        jdbc.update("UPDATE products SET is_pre_order = TRUE, pre_order_days = 10 WHERE id = ?", o.sku().productId());
        confirm(o);
        OffsetDateTime due = col(o, "shipping_expected_at", OffsetDateTime.class);
        assertThat(ChronoUnit.HOURS.between(now(), due)).isBetween(239L, 240L);
        shop(o, "/prepare", null).andExpect(status().isOk());
        assertThat(col(o, "shipping_expected_at", OffsetDateTime.class)).isEqualTo(due);

        Order late = cod();
        confirm(late);
        due(late, now().minusDays(6));
        warned(late, now());
        shop(late, "/prepare", null).andExpect(status().isOk());
        assertThat(col(late, "handover_final_notice_at", OffsetDateTime.class)).isNull();
        assertThat(lifecycle.checkHandover(late.id(), now().plusDays(2))).isEqualTo(HandoverStep.REMINDED);
    }

    @Test
    void neverCancelsWhileAWaybillIsBeingCreatedOrExists() throws Exception {
        Order o = cod();
        confirm(o);
        shop(o, "/prepare", null).andExpect(status().isOk());
        due(o, now().minusDays(8));
        warned(o, now().minusDays(2));
        jdbc.update("UPDATE orders SET shipment_claim_until = ? WHERE id = ?", now().plusMinutes(2), o.id());
        assertThat(lifecycle.checkHandover(o.id(), now())).isEqualTo(HandoverStep.NONE);
        jdbc.update("UPDATE orders SET shipment_claim_until = NULL WHERE id = ?", o.id());
        shop(o, "/shipments", "{\"carrier\":\"GHN\"}").andExpect(status().isCreated());
        assertThat(lifecycle.checkHandover(o.id(), now())).isEqualTo(HandoverStep.NONE);
        assertThat(state(o)).isEqualTo("READY_FOR_PICKUP");
    }

    @Test
    void waybillAndAutoCancelAtTheSameTimeNeverBothWin() throws Exception {
        Order o = cod();
        confirm(o);
        shop(o, "/prepare", null).andExpect(status().isOk());
        due(o, now().minusDays(8));
        warned(o, now().minusDays(2));
        var ship = CompletableFuture.supplyAsync(() -> {
            try {
                return shop(o, "/shipments", "{\"carrier\":\"GHN\"}").andReturn().getResponse().getStatus();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        HandoverStep step = lifecycle.checkHandover(o.id(), now());
        int http = ship.get();
        if (step == HandoverStep.CANCELLED) {
            assertThat(http).isEqualTo(409);
            assertAutoCancelled(o);
        } else {
            assertThat(http).isEqualTo(201);
            assertThat(state(o)).isEqualTo("READY_FOR_PICKUP");
        }
    }

    // ===== Đơn shop bấm giao lại sau khi hàng hoàn về (policy 10.5) =====

    /** Hàng đi một lượt rồi về shop, shop bấm giao lại nhưng chưa tạo vận đơn mới. */
    private void redelivering(Order o) throws Exception {
        confirm(o);
        shop(o, "/prepare", null).andExpect(status().isOk());
        String tracking = json(shop(o, "/shipments", "{\"carrier\":\"GHN\"}").andExpect(status().isCreated()).andReturn(),
                "$.data.tracking_code");
        for (String s : List.of("picked", "delivery_fail", "returned")) {
            clock.advance(java.time.Duration.ofSeconds(60));
            mvc.perform(post("/api/v1/shipping/GHN/webhook/c4-test").contentType("application/json").content(
                    "{\"OrderCode\":\"" + tracking + "\",\"Status\":\"" + s + "\",\"Time\":\"" + clock.instant() + "\"}"))
                    .andExpect(status().isOk());
        }
        shop(o, "/redeliver", null).andExpect(status().isOk());
        assertThat(state(o)).isEqualTo("PREPARING");
    }

    @Test
    void redeliveryThatNeverHappensIsCancelledWithBothTripsPaidByThePlatform() throws Exception {
        Order o = online("VNPAY");
        redelivering(o);
        due(o, now().minusDays(8));
        warned(o, now().minusDays(2));
        assertThat(lifecycle.checkHandover(o.id(), now())).isEqualTo(HandoverStep.CANCELLED);
        assertAutoCancelled(o);
        assertThat(refundReason(o)).isEqualTo("DELIVERY_FAILED_RETURNED");
        assertThat(col(o, "payment_status", String.class)).isEqualTo("REFUNDED");
        assertLedgerBalanced(o);
        assertThat(jdbc.queryForObject("SELECT sum(credit - debit) > 0 FROM financial_ledger WHERE order_id = ? "
                + "AND account = 'SHIPPING_PAYABLE'", Boolean.class, o.id())).isTrue();   // hãng vẫn phải được trả hai lượt
    }

    @Test
    void buyerCanCancelARedeliveryBeforeANewWaybillExists() throws Exception {
        Order o = cod();
        redelivering(o);
        mvc.perform(get("/api/v1/me/orders/" + o.id()).header("Authorization", auth(o.buyer())))
                .andExpect(jsonPath("$.data.allowed_actions").value(org.hamcrest.Matchers.hasItem("CANCEL")));
        mvc.perform(post("/api/v1/me/orders/" + o.id() + "/cancel").header("Authorization", auth(o.buyer()))
                .contentType("application/json").content("{\"reason_code\":\"CHANGE_OF_MIND\"}")).andExpect(status().isOk());
        assertThat(state(o)).isEqualTo("CANCELLED");
        assertThat(jdbc.queryForObject("SELECT status FROM escrow_ledgers WHERE order_id = ?", String.class, o.id()))
                .isEqualTo("REFUNDED");
        assertLedgerBalanced(o);
        assertThat(jdbc.queryForObject("SELECT sum(credit - debit) > 0 FROM financial_ledger WHERE order_id = ? "
                + "AND account = 'SHIPPING_PAYABLE'", Boolean.class, o.id())).isTrue();
    }

    @Test
    void pagesShowTheDeadlineAndLateOrdersComeFirst() throws Exception {
        Order o = cod();
        confirm(o);
        due(o, now().minusHours(1));
        long address = jdbc.queryForObject("SELECT id FROM addresses WHERE user_id = ? LIMIT 1", Long.class, o.buyer());
        long session = Long.parseLong(json(place(o.buyer(), address, "COD", addLine(o.buyer(), o.sku().variantId(), 1))
                .andExpect(status().isCreated()).andReturn(), "$.data.id"));
        confirm(new Order(orderOf(session, o.sku().vendorUserId()), o.buyer(), o.sku()));   // đơn mới hơn, chưa trễ

        mvc.perform(get("/api/v1/me/orders/" + o.id()).header("Authorization", auth(o.buyer())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.handover.overdue").value(true))
                .andExpect(jsonPath("$.data.handover.auto_cancel_at").exists());
        String seller = "Bearer " + jwtService.issue(o.sku().vendorUserId(), UserRole.VENDOR, 1L).token();
        mvc.perform(get("/api/v1/seller/orders?tab=TO_PREPARE").header("Authorization", seller))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].id").value(o.id()))
                .andExpect(jsonPath("$.data[0].handover.overdue").value(true))
                .andExpect(jsonPath("$.data[1].handover.overdue").value(false));
        mvc.perform(get("/api/v1/seller/dashboard").header("Authorization", seller)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.work_queue.orders_overdue").value(1))
                .andExpect(jsonPath("$.data.work_queue.orders_to_prepare").value(2));
    }
}
