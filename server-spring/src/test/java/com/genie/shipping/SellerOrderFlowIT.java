package com.genie.shipping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.common.domain.UserRole;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.security.ClientInfo;
import com.genie.order.order.application.AutoConfirmOrdersJob;
import com.genie.order.order.application.ReturnDecisionTimeoutJob;
import com.genie.payment.PaymentTestSupport;
import com.genie.payment.cod.application.CodReconciliationService;
import com.genie.payment.cod.application.CodRemittanceMatcher;
import com.genie.payment.cod.application.CodStatementParser;
import com.genie.payment.sepay.application.BankTransferMatcher;
import com.genie.support.OrderTestData.Sku;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

/**
 * Các ca C4 còn nợ (plan C4 H03.04, H05.04, H06.06, H07.04; plan sửa C4 S05.01, S05.02, S05.05, S05.06): từ chối đơn COD /
 * online (hoàn tồn, ký quỹ), tự xác nhận 24 giờ, hành trình webhook (giao lại, giao xong, hoàn hàng), đối soát chặt.
 * Cùng thuộc tính với {@link FulfillmentFlowIT} để dùng chung ngữ cảnh Spring.
 */
@TestPropertySource(properties = {"GHN_WEBHOOK_SECRET=c4-test", "CARRIER_MODE=stub"})
class SellerOrderFlowIT extends PaymentTestSupport {

    @Autowired AutoConfirmOrdersJob autoConfirm;
    @Autowired CodRemittanceMatcher matcher;
    @Autowired CodReconciliationService reconciliation;
    @Autowired ReturnDecisionTimeoutJob returnTimeout;

    private record Placed(long shop, long orderId, Sku sku, long total) {
    }

    private Placed placeCod(int stock) throws Exception {
        long buyer = buyer();
        long address = data.address(buyer, 79, "26740", true);
        long shop = data.shop();
        data.pickup(shop, 79, "26740");
        Sku sku = data.sku(shop, 100_000, stock);
        long session = Long.parseLong(json(place(buyer, address, "COD", addLine(buyer, sku.variantId(), 1))
                .andExpect(status().isCreated()).andReturn(), "$.data.id"));
        long order = jdbc.queryForObject("SELECT id FROM orders WHERE checkout_session_id = ?", Long.class, session);
        return new Placed(shop, order, sku, grandTotal(order));
    }

    private Placed placePaidOnline() throws Exception {
        var p = placeOneShop("VNPAY", 200_000);
        ipn(vnpayCallback(latestCode(p.sessionId()), p.amount(), true));
        long order = jdbc.queryForObject("SELECT id FROM orders WHERE checkout_session_id = ?", Long.class,
                p.sessionId());
        assertThat(orderStatus(order)).isEqualTo("PAID");
        return new Placed(p.a().vendorUserId(), order, p.a(), grandTotal(order));
    }

    private String seller(long shop) {
        return "Bearer " + jwtService.issue(shop, UserRole.VENDOR, 1L).token();
    }

    private void step(Placed p, String action) throws Exception {
        mvc.perform(post("/api/v1/seller/orders/" + p.orderId() + action).header("Authorization", seller(p.shop())))
                .andExpect(status().isOk());
    }

    private String handOver(Placed p) throws Exception {
        step(p, "/confirm");
        step(p, "/prepare");
        return json(mvc.perform(post("/api/v1/seller/orders/" + p.orderId() + "/shipments")
                .header("Authorization", seller(p.shop())).header("Idempotency-Key", "k-" + p.orderId())
                .contentType("application/json").content("{\"carrier\":\"GHN\"}"))   // mặc định hãng đề xuất là GHTK
                .andExpect(status().isCreated()).andReturn(), "$.data.tracking_code");
    }

    private void webhook(String tracking, String status, Instant at) throws Exception {
        mvc.perform(post("/api/v1/shipping/GHN/webhook/c4-test").contentType("application/json")
                .content("{\"OrderCode\":\"" + tracking + "\",\"Status\":\"" + status + "\",\"Time\":\"" + at + "\"}"))
                .andExpect(status().isOk());
    }

    private String orderStatus(long order) {
        return jdbc.queryForObject("SELECT status FROM orders WHERE id = ?", String.class, order);
    }

    private String escrowStatus(long order) {
        return jdbc.queryForObject("SELECT status FROM escrow_ledgers WHERE order_id = ?", String.class, order);
    }

    private long grandTotal(long order) {
        return jdbc.queryForObject("SELECT grand_total FROM orders WHERE id = ?", Long.class, order);
    }

    // ===== UC-LOG-01 — lọc theo ngày đặt (plan quét toàn diện N08.01–02) =====

    private org.springframework.test.web.servlet.ResultActions list(long shop, String query) throws Exception {
        return mvc.perform(get("/api/v1/seller/orders" + query).header("Authorization", seller(shop)));
    }

    @Test
    void placedDateFilterUsesVietnameseDaysAndTabCountsFollowIt() throws Exception {
        Placed p = placeCod(8);
        String[] times = {"2026-03-09T23:59:59+07:00", "2026-03-10T00:00:00+07:00", "2026-03-10T23:59:59+07:00",
                "2026-03-11T00:00:00+07:00"};
        jdbc.update("UPDATE orders SET created_at = CAST(? AS TIMESTAMPTZ) WHERE id = ?", times[0], p.orderId());
        for (int i = 1; i < times.length; i++) {   // ba đơn nữa của cùng shop
            long buyer = buyer();
            long address = data.address(buyer, 79, "26740", true);
            long session = Long.parseLong(json(place(buyer, address, "COD", addLine(buyer, p.sku().variantId(), 1))
                    .andExpect(status().isCreated()).andReturn(), "$.data.id"));
            jdbc.update("UPDATE orders SET created_at = CAST(? AS TIMESTAMPTZ) WHERE checkout_session_id = ?", times[i],
                    session);
        }

        list(p.shop(), "?from=2026-03-10&to=2026-03-10").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.summary.counts.ALL").value(2))
                .andExpect(jsonPath("$.summary.counts.NEW").value(2));
        list(p.shop(), "?from=2026-03-10").andExpect(jsonPath("$.summary.counts.ALL").value(3));
        list(p.shop(), "?to=2026-03-10").andExpect(jsonPath("$.summary.counts.ALL").value(3));
        list(p.shop(), "?from=&to=").andExpect(jsonPath("$.summary.counts.ALL").value(4));   // ô để trống
        list(p.shop(), "?from=2026-04-01").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0)).andExpect(jsonPath("$.summary.counts.ALL").value(0));
        list(p.shop(), "?tab=CANCELLED&from=2026-03-10").andExpect(jsonPath("$.data.length()").value(0))
                .andExpect(jsonPath("$.summary.counts.NEW").value(3));
    }

    @Test
    void badDatesAreRejected() throws Exception {
        long shop = data.shop();
        list(shop, "?from=2026-03-11&to=2026-03-10").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("GNE-VAL-4220"));
        list(shop, "?from=10/03/2026").andExpect(status().isUnprocessableEntity());
        list(shop, "?to=2026-02-30").andExpect(status().isUnprocessableEntity());
    }

    // ===== UC-LOG-16 3a — từ chối =====

    @Test
    void rejectingCodOrderRestocksAndClosesUncollectedEscrow() throws Exception {
        Placed p = placeCod(8);
        assertThat(data.stock(p.sku().variantId())).isEqualTo(7);
        assertThat(escrowStatus(p.orderId())).isEqualTo("PENDING_FUNDING");
        mvc.perform(post("/api/v1/seller/orders/" + p.orderId() + "/reject").header("Authorization", seller(p.shop()))
                .contentType("application/json").content("{\"reason_code\":\"OUT_OF_STOCK\"}"))
                .andExpect(status().isOk());
        assertThat(orderStatus(p.orderId())).isEqualTo("CANCELLED_BY_VENDOR");
        assertThat(data.stock(p.sku().variantId())).isEqualTo(8);
        assertThat(escrowStatus(p.orderId())).isEqualTo("REFUNDED");
        assertThat(jdbc.queryForObject("SELECT cancel_reason FROM orders WHERE id = ?", String.class, p.orderId()))
                .isEqualTo("OUT_OF_STOCK");
    }

    @Test
    void rejectingPaidOnlineOrderRestocksAndRefundsTheCustomer() throws Exception {
        Placed p = placePaidOnline();
        int stock = data.stock(p.sku().variantId());
        mvc.perform(post("/api/v1/seller/orders/" + p.orderId() + "/reject").header("Authorization", seller(p.shop()))
                .contentType("application/json").content("{\"reason_code\":\"WRONG_PRICE\",\"note\":\"Sai giá\"}"))
                .andExpect(status().isOk());
        assertThat(data.stock(p.sku().variantId())).isEqualTo(stock + 1);
        // C8 D17: CancellationRefunds thật — yêu cầu hệ thống hoàn VNPay ngay sau commit
        assertThat(escrowStatus(p.orderId())).isEqualTo("REFUNDED");
        assertThat(jdbc.queryForObject("SELECT status FROM refund_requests WHERE order_id = ? AND system_generated",
                String.class, p.orderId())).isEqualTo("REFUNDED");
    }

    @Test
    void cannotRejectAfterHandover() throws Exception {
        Placed p = placeCod(5);
        handOver(p);
        mvc.perform(post("/api/v1/seller/orders/" + p.orderId() + "/reject").header("Authorization", seller(p.shop()))
                .contentType("application/json").content("{\"reason_code\":\"OUT_OF_STOCK\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("GNE-ORD-4092"));
    }

    // ===== UC-LOG-16 3b — tự xác nhận =====

    @Test
    void autoConfirmsOnlyOrdersWaitingOver24Hours() throws Exception {
        Placed old = placeCod(5);
        Placed fresh = placeCod(5);
        OffsetDateTime now = OffsetDateTime.now(clock);
        jdbc.update("UPDATE orders SET created_at = ? WHERE id = ?", Timestamp.from(now.minusHours(25).toInstant()),
                old.orderId());
        jdbc.update("UPDATE orders SET created_at = ? WHERE id = ?", Timestamp.from(now.minusHours(23).toInstant()),
                fresh.orderId());
        for (int i = 0; i < 50 && "PENDING_PAYMENT".equals(orderStatus(old.orderId())); i++) {
            autoConfirm.run();   // CSDL test dùng chung — có thể có đơn cũ của test khác xếp trước
        }
        assertThat(orderStatus(old.orderId())).isEqualTo("CONFIRMED");
        assertThat(jdbc.queryForObject("SELECT auto_confirmed FROM orders WHERE id = ?", Boolean.class, old.orderId()))
                .isTrue();
        assertThat(orderStatus(fresh.orderId())).isEqualTo("PENDING_PAYMENT");
    }

    // ===== UC-LOG-03 — hành trình =====

    @Test
    void failedDeliveryIsRetriedThenDeliveredAndEscrowReleaseIsScheduled() throws Exception {
        Placed p = placeCod(5);
        String tracking = handOver(p);
        Instant t = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        webhook(tracking, "picked", t);
        assertThat(orderStatus(p.orderId())).isEqualTo("DELIVERING");
        webhook(tracking, "delivery_fail", t.plusSeconds(60));
        assertThat(orderStatus(p.orderId())).isEqualTo("DELIVERY_FAILED");
        webhook(tracking, "picking", t.plusSeconds(30));                    // sự kiện cũ tới muộn — không kéo lùi
        webhook(tracking, "delivering", t.plusSeconds(120));
        assertThat(orderStatus(p.orderId())).isEqualTo("DELIVERING");
        Instant delivered = t.plusSeconds(180);
        webhook(tracking, "delivered", delivered);
        assertThat(orderStatus(p.orderId())).isEqualTo("DELIVERED");
        assertThat(jdbc.queryForObject("SELECT release_eligible_at FROM escrow_ledgers WHERE order_id = ?",
                Timestamp.class, p.orderId()).toInstant()).isEqualTo(delivered.plus(Duration.ofDays(7)));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM shipment_events e JOIN shipment_trackings s "
                + "ON s.id = e.shipment_id WHERE s.order_id = ?", Integer.class, p.orderId())).isEqualTo(5);
    }

    private void returnToShop(String tracking) throws Exception {
        Instant t = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        webhook(tracking, "picked", t);
        webhook(tracking, "delivery_fail", t.plusSeconds(60));
        webhook(tracking, "returned", t.plusSeconds(120));
    }

    // ===== Hàng hoàn về shop — chờ xử lý (plan 2026-12-18) =====

    @Test
    void returnedCodOrderWaitsForShopThenRestocksAndClosesEscrow() throws Exception {
        Placed p = placeCod(5);
        returnToShop(handOver(p));
        assertThat(orderStatus(p.orderId())).isEqualTo("RETURNED_AWAITING_ACTION");   // chưa kết thúc ngay
        assertThat(data.stock(p.sku().variantId())).isEqualTo(4);
        assertThat(escrowStatus(p.orderId())).isEqualTo("PENDING_FUNDING");
        assertThat(jdbc.queryForObject("SELECT return_decision_due_at IS NOT NULL FROM orders WHERE id = ?",
                Boolean.class, p.orderId())).isTrue();
        step(p, "/confirm-return-refund");
        assertThat(orderStatus(p.orderId())).isEqualTo("RETURNED_TO_VENDOR");
        assertThat(data.stock(p.sku().variantId())).isEqualTo(5);
        assertThat(escrowStatus(p.orderId())).isEqualTo("REFUNDED");
        mvc.perform(get("/api/v1/seller/orders/" + p.orderId()).header("Authorization", seller(p.shop())))
                .andExpect(jsonPath("$.data.restocked").value(true))
                .andExpect(jsonPath("$.data.refund").value(org.hamcrest.Matchers.nullValue()));   // COD: không có tiền để hoàn
        mvc.perform(post("/api/v1/seller/orders/" + p.orderId() + "/redeliver").header("Authorization", seller(p.shop())))
                .andExpect(status().isConflict());
    }

    @Test
    void returnedOrderCanBeRedeliveredWithNewWaybillChargedToShop() throws Exception {
        Placed p = placePaidOnline();
        String first = handOver(p);
        returnToShop(first);
        BigDecimal subsidyBefore = jdbc.queryForObject("SELECT shop_shipping_subsidy FROM escrow_ledgers WHERE order_id = ?",
                BigDecimal.class, p.orderId());
        step(p, "/redeliver");
        assertThat(orderStatus(p.orderId())).isEqualTo("PREPARING");
        String second = json(mvc.perform(post("/api/v1/seller/orders/" + p.orderId() + "/shipments")
                .header("Authorization", seller(p.shop())).header("Idempotency-Key", "k2-" + p.orderId())
                .contentType("application/json").content("{\"carrier\":\"GHN\"}"))
                .andExpect(status().isCreated()).andReturn(), "$.data.tracking_code");
        assertThat(second).isNotEqualTo(first).endsWith("-G2");
        assertThat(orderStatus(p.orderId())).isEqualTo("READY_FOR_PICKUP");
        BigDecimal subsidyAfter = jdbc.queryForObject("SELECT shop_shipping_subsidy FROM escrow_ledgers WHERE order_id = ?",
                BigDecimal.class, p.orderId());
        assertThat(subsidyAfter).isGreaterThan(subsidyBefore);   // phí vận đơn giao lại shop chịu
        webhook(second, "delivered", clock.instant().truncatedTo(ChronoUnit.SECONDS).plusSeconds(600));
        assertThat(orderStatus(p.orderId())).isEqualTo("DELIVERED");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refund_requests WHERE order_id = ?", Integer.class,
                p.orderId())).isZero();
        mvc.perform(get("/api/v1/seller/orders/" + p.orderId()).header("Authorization", seller(p.shop())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.shipment.tracking_code").value(second))
                .andExpect(jsonPath("$.data.previous_shipments[0].tracking_code").value(first))
                .andExpect(jsonPath("$.data.previous_shipments[0].status").value("RETURNED"))
                .andExpect(jsonPath("$.data.redelivery_fee").value(org.hamcrest.Matchers.greaterThan(0.0)))
                .andExpect(jsonPath("$.data.restocked").value(false));
    }

    @Test
    void returnedOnlineOrderIsRefundedWhenDecisionWindowExpires() throws Exception {
        Placed p = placePaidOnline();
        returnToShop(handOver(p));
        assertThat(returnTimeout.run()).isZero();   // chưa tới hạn
        jdbc.update("UPDATE orders SET return_decision_due_at = ? WHERE id = ?",
                OffsetDateTime.now(clock).minusMinutes(1), p.orderId());
        assertThat(returnTimeout.run()).isEqualTo(1);
        assertThat(orderStatus(p.orderId())).isIn("RETURNED_TO_VENDOR", "REFUNDED");   // REFUNDED khi cổng hoàn xong
        assertThat(jdbc.queryForObject("SELECT reason FROM refund_requests WHERE order_id = ? AND system_generated",
                String.class, p.orderId())).isEqualTo("DELIVERY_FAILED_RETURNED");
    }

    @Test
    void unknownCarrierIsNotFound() throws Exception {
        mvc.perform(post("/api/v1/shipping/DHL/webhook/c4-test").contentType("application/json")
                .content("{\"OrderCode\":\"X\",\"Status\":\"picked\",\"Time\":\"2026-12-03T00:00:00Z\"}"))
                .andExpect(status().isNotFound());
    }

    // ===== UC-LOG-03 luồng phụ — đối soát COD (Q1) =====

    @Test
    void reconciliationNeedsEveryLineMatchedEvenWhenBalanced() throws Exception {
        Placed p = placeCod(5);
        String tracking = handOver(p);
        webhook(tracking, "delivered", clock.instant().truncatedTo(ChronoUnit.SECONDS));
        long id = matcher.match(new BankTransferMatcher.Incoming(9_000_000 + p.orderId(), p.orderId(), "IN",
                p.total() - 1_000 + 5_000, "GHN COD", "BANK-C4-" + p.orderId(), null, OffsetDateTime.now(clock),
                null, null, null)).matchedId();
        var lines = List.of(new CodStatementParser.Line(tracking, p.total(), 1_000),
                new CodStatementParser.Line("GHN-KHONG-CO", 5_000, 0));
        assertThat(reconciliation.preview(id, lines).totals().isBalanced()).isTrue();
        var error = assertThrows(BusinessException.class,
                () -> reconciliation.confirm(id, "cod.csv", lines, p.shop(), ClientInfo.system()));
        assertThat(error.getErrorCode()).isEqualTo(ErrorCode.COD_UNBALANCED);
        assertThat(escrowStatus(p.orderId())).isEqualTo("PENDING_FUNDING");
        assertThat(orderStatus(p.orderId())).isEqualTo("DELIVERED");
    }
}
