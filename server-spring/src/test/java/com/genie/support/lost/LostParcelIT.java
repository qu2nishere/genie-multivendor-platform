package com.genie.support.lost;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.common.mail.MailTemplate;
import com.genie.payment.escrow.application.EscrowReleaseJob;
import com.genie.shipping.shipment.application.CarrierWebhookService;
import com.genie.shipping.shipment.domain.CarrierType;
import com.genie.support.FakeEmailSender;
import com.genie.support.OrderTestData;
import com.genie.support.refund.RefundTestSupport;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** Hàng thất lạc chiều đi (policy 10.6; plan sửa sổ cái L03.11). */
class LostParcelIT extends RefundTestSupport {

    @Autowired
    CarrierWebhookService carrier;

    @Autowired
    EscrowReleaseJob releaseJob;

    /** Đơn đã trả (VNPay / VietQR) hoặc COD, hãng đã lấy hàng, đang giao. */
    One inTransit(String method, long price, int qty) throws Exception {
        long u = buyer();
        long addr = data.address(u, 79, "26740", true);
        long shop = data.shop();
        data.pickup(shop, 79, "26740");
        OrderTestData.Sku sku = data.sku(shop, price, 50);
        long line = addLine(u, sku.variantId(), qty);
        var r = place(u, addr, method, line).andExpect(status().isCreated()).andReturn();
        long session = Long.parseLong(json(r, "$.data.id"));
        long total = Long.parseLong(json(r, "$.data.summary.grand_total"));
        if ("VNPAY".equals(method)) {
            ipn(vnpayCallback(latestCode(session), total, true));
        } else if ("VIETQR".equals(method)) {
            sepay("in", total, latestCode(session)).andExpect(status().isOk());
        }
        long orderId = jdbc.queryForObject("SELECT id FROM orders WHERE checkout_session_id = ?", Long.class, session);
        shipment(orderId, now().minusDays(1));
        setStatus(orderId, "DELIVERING");
        return new One(orderId, u, shop, sku.variantId(), session);
    }

    void carrierSays(long orderId, String raw, OffsetDateTime at) {
        carrier.apply(CarrierType.GHN, "GHN" + orderId, raw, at, "Kho", raw);
    }

    Map<String, Object> claim(long orderId) {
        return jdbc.queryForMap("SELECT * FROM carrier_claims WHERE order_id = ? ORDER BY id DESC LIMIT 1", orderId);
    }

    long claimId(long orderId) {
        return ((Number) claim(orderId).get("id")).longValue();
    }

    ResultActions claimAction(String token, long claimId, String action, String body) throws Exception {
        var req = post("/api/v1/admin/carrier-claims/" + claimId + "/" + action).header(HttpHeaders.AUTHORIZATION, token)
                .header("Idempotency-Key", "k-" + action + "-" + claimId).contentType(MediaType.APPLICATION_JSON);
        return mvc.perform(body == null ? req : req.content(body));
    }

    long escrowLiability(long orderId) {
        return jdbc.queryForObject("SELECT coalesce(sum(credit - debit), 0) FROM financial_ledger "
                + "WHERE order_id = ? AND account = 'ESCROW_LIABILITY'", BigDecimal.class, orderId).longValue();
    }

    /** Thư mất kiện gửi shop (chờ luồng gửi chạy xong). */
    FakeEmailSender.SentMail shopMail(long vendor) throws InterruptedException {
        String to = jdbc.queryForObject("SELECT email FROM users WHERE id = ?", String.class, vendor);
        for (int i = 0; i < 100; i++) {
            var got = mails.last(to, MailTemplate.LOST_PARCEL_SHOP);
            if (got.isPresent()) {
                return got.get();
            }
            Thread.sleep(50);
        }
        throw new AssertionError("Shop chưa nhận thư mất kiện");
    }

    int shopMailRows(long vendor) {
        return jdbc.queryForObject("SELECT count(*) FROM notifications WHERE user_id = ? AND channel = 'EMAIL' "
                + "AND template_key = 'LOST_PARCEL_SHOP'", Integer.class, vendor);
    }

    int inbox(long userId, String titlePart) {
        return jdbc.queryForObject("SELECT count(*) FROM notifications WHERE user_id = ? AND channel = 'IN_APP' "
                + "AND title LIKE ?", Integer.class, userId, "%" + titlePart + "%");
    }

    @Test
    void prepaidLostParcelRefundsTheBuyerPaysTheShopAndKeepsStock() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = inTransit("VNPAY", 500_000, 1);
        int stock = stockOf(o.variantId());
        long grand = grandTotal(o.orderId());

        carrierSays(o.orderId(), "lost", now());
        carrierSays(o.orderId(), "lost", now());   // webhook gửi lại: không mở khoản thứ hai
        assertThat(jdbc.queryForObject("SELECT count(*) FROM carrier_claims WHERE order_id = ?", Integer.class,
                o.orderId())).isEqualTo(1);
        assertThat(claim(o.orderId()).get("status")).isEqualTo("PENDING_REVIEW");
        assertThat(claim(o.orderId()).get("kind")).isEqualTo("LOST_OUTBOUND");
        assertThat(claim(o.orderId()).get("shipment_status_before")).isEqualTo("IN_TRANSIT");
        assertThat(orderStatus(o.orderId())).isEqualTo("DELIVERING");   // chưa tự hoàn (S3)
        assertThat(inbox(o.buyer(), "báo thất lạc")).isEqualTo(1);
        assertThat(inbox(o.vendor(), "báo thất lạc")).isEqualTo(1);

        BigDecimal before = wallet(o.vendor());
        long id = claimId(o.orderId());
        adminGet(staff, "/carrier-claims/" + id).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.preview.customer_cash").value(grand))
                .andExpect(jsonPath("$.data.order.code").isNotEmpty());
        claimAction(staff, id, "confirm", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OPEN"));

        Map<String, Object> order = jdbc.queryForMap("SELECT * FROM orders WHERE id = ?", o.orderId());
        assertThat(order.get("status")).isEqualTo("CANCELLED");
        assertThat(order.get("cancelled_by")).isEqualTo("SYSTEM");
        assertThat(order.get("cancel_reason")).isEqualTo("CARRIER_LOST");
        assertThat(stockOf(o.variantId())).isEqualTo(stock);   // hàng đã mất — không trả kho

        Map<String, Object> rr = jdbc.queryForMap("SELECT * FROM refund_requests WHERE order_id = ?", o.orderId());
        assertThat(rr.get("reason")).isEqualTo("CARRIER_LOST");
        assertThat(rr.get("status")).isEqualTo("REFUNDED");
        String ref = (String) rr.get("refund_code");
        assertThat(ledger(ref, "CARRIER_CLAIM_RECEIVABLE", false)).isEqualTo(grand);
        assertThat(ledger(ref, "GATEWAY_CLEARING", true)).isEqualTo(grand);
        assertLedgerBalanced(ref);

        assertThat(escrowStatus(o.orderId())).isEqualTo("RELEASED");   // shop nhận ngay (S4)
        BigDecimal net = (BigDecimal) escrow(o.orderId()).get("net_amount");
        assertThat(net).isEqualByComparingTo("475000");              // 500.000 − hoa hồng 5%
        assertThat(wallet(o.vendor())).isEqualByComparingTo(before.add(net));
        assertThat(escrowLiability(o.orderId())).isZero();
        assertThat(((BigDecimal) claim(o.orderId()).get("advanced_amount")).longValue()).isEqualTo(grand);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM system_logs WHERE action_type = 'PARCEL_LOST_CONFIRMED' "
                + "AND reference_id = ?", Integer.class, String.valueOf(id))).isEqualTo(1);

        claimAction(staff, id, "confirm", null).andExpect(status().isConflict())   // xác nhận lần hai
                .andExpect(jsonPath("$.code").value("GNE-LOG-4093"));
        assertThat(wallet(o.vendor())).isEqualByComparingTo(before.add(net));

        // N08.03–04: shop nhận đúng một thư, ghi đúng số tiền đã vào ví
        FakeEmailSender.SentMail mail = shopMail(o.vendor());
        assertThat(mail.variables()).containsEntry("amount", "475.000 ₫").containsEntry("held", false)
                .containsEntry("returnLeg", false).containsEntry("code", jdbc.queryForObject(
                        "SELECT order_code FROM orders WHERE id = ?", String.class, o.orderId()));
        assertThat(shopMailRows(o.vendor())).isEqualTo(1);
    }

    @Test
    void codLostParcelFundsTheEscrowFromTheClaimAndChargesTheBuyerNothing() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = inTransit("COD", 500_000, 1);
        long grand = grandTotal(o.orderId());
        String code = jdbc.queryForObject("SELECT order_code FROM orders WHERE id = ?", String.class, o.orderId());
        carrierSays(o.orderId(), "lost", now());
        BigDecimal before = wallet(o.vendor());

        claimAction(staff, claimId(o.orderId()), "confirm", null).andExpect(status().isOk());
        assertThat(orderStatus(o.orderId())).isEqualTo("CANCELLED");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refund_requests WHERE order_id = ?", Integer.class,
                o.orderId())).isZero();   // khách chưa trả gì
        assertThat(ledger(code, "CARRIER_CLAIM_RECEIVABLE", false)).isEqualTo(grand);
        assertThat(escrowStatus(o.orderId())).isEqualTo("RELEASED");
        assertThat(wallet(o.vendor())).isEqualByComparingTo(before.add(new BigDecimal("475000")));
        assertThat(escrowLiability(o.orderId())).isZero();
        assertThat(((BigDecimal) claim(o.orderId()).get("advanced_amount")).longValue()).isEqualTo(grand);
        assertThat(inbox(o.buyer(), "hủy do thất lạc")).isEqualTo(1);
    }

    @Test
    void lostWhileReturningAfterAFailedDeliveryCanStillBeClosed() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = inTransit("VIETQR", 300_000, 1);
        carrierSays(o.orderId(), "delivery_fail", now().minusHours(3));
        carrierSays(o.orderId(), "returning", now().minusHours(2));
        assertThat(orderStatus(o.orderId())).isEqualTo("RETURNING");
        carrierSays(o.orderId(), "lost", now());
        claimAction(staff, claimId(o.orderId()), "confirm", null).andExpect(status().isOk());
        assertThat(orderStatus(o.orderId())).isEqualTo("CANCELLED");
        // VietQR: lệnh chuyển khoản tay chờ nhân viên — chưa ra tiền thì chưa ghi khoản đòi
        Map<String, Object> rr = jdbc.queryForMap("SELECT * FROM refund_requests WHERE order_id = ?", o.orderId());
        long rrId = ((Number) rr.get("id")).longValue();
        assertThat(paymentRefund(rrId).get("status")).isEqualTo("PENDING");
        long cash = ((BigDecimal) rr.get("refund_amount")).longValue();
        sepay("out", cash, "MB chuyen tien TRRF" + rrId).andExpect(status().isOk());
        assertThat(rrStatus(rrId)).isEqualTo("REFUNDED");
        assertThat(((BigDecimal) claim(o.orderId()).get("advanced_amount")).longValue()).isEqualTo(cash);
    }

    @Test
    void foundParcelIsDismissedAndTheLatestCarrierStatusApplies() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = inTransit("VNPAY", 200_000, 1);
        carrierSays(o.orderId(), "lost", now().minusHours(2));
        carrierSays(o.orderId(), "delivered", now().minusHours(1));   // hãng tìm lại và đã giao trong lúc chờ
        assertThat(orderStatus(o.orderId())).isEqualTo("DELIVERING");  // không tự đóng
        assertThat(jdbc.queryForObject("SELECT count(*) FROM admin_notifications WHERE title LIKE ?", Integer.class,
                "%vận đơn đang chờ xác minh thất lạc%")).isPositive();

        long id = claimId(o.orderId());
        claimAction(staff, id, "dismiss", "{\"note\":\"\"}").andExpect(status().isUnprocessableEntity());
        claimAction(staff, id, "dismiss", "{\"note\":\"Hãng đã tìm thấy\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DISMISSED"));
        assertThat(orderStatus(o.orderId())).isEqualTo("DELIVERED");
        assertThat(jdbc.queryForObject("SELECT status FROM shipment_trackings WHERE order_id = ?", String.class,
                o.orderId())).isEqualTo("DELIVERED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("HELD");
        claimAction(staff, id, "confirm", null).andExpect(status().isConflict());
        assertThat(shopMailRows(o.vendor())).isZero();   // tìm thấy hàng thì không có thư mất kiện
    }

    /** Hãng tìm thấy nhưng chưa gửi tin mới: tin cuối vẫn là "lost", bỏ qua khoản đòi không được mở lại chính nó. */
    @Test
    void foundParcelIsDismissedBeforeTheCarrierSendsAnythingNew() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = inTransit("VNPAY", 200_000, 1);
        carrierSays(o.orderId(), "lost", now().minusHours(2));

        claimAction(staff, claimId(o.orderId()), "dismiss", "{\"note\":\"Hãng đã tìm thấy ở kho\"}").andExpect(status().isOk());
        assertThat(claim(o.orderId()).get("status")).isEqualTo("DISMISSED");
        assertThat(jdbc.queryForObject("SELECT status FROM shipment_trackings WHERE order_id = ?", String.class,
                o.orderId())).isNotEqualTo("LOST");

        carrierSays(o.orderId(), "delivered", now().minusHours(1));
        assertThat(orderStatus(o.orderId())).isEqualTo("DELIVERED");
    }

    @Test
    void frozenEscrowPaysTheShopOnlyAfterUnfreeze() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = inTransit("VNPAY", 210_000, 1);
        carrierSays(o.orderId(), "lost", now());
        long escrow = ((Number) escrow(o.orderId()).get("id")).longValue();
        admin(staff, "/escrows/" + escrow + "/freeze", "{\"reason\":\"Nghi báo mất giả\"}").andExpect(status().isOk());
        BigDecimal before = wallet(o.vendor());

        claimAction(staff, claimId(o.orderId()), "confirm", null).andExpect(status().isOk());
        assertThat(escrowStatus(o.orderId())).isEqualTo("FROZEN");
        assertThat(wallet(o.vendor())).isEqualByComparingTo(before);
        assertThat(shopMail(o.vendor()).variables()).containsEntry("held", true);   // không hứa tiền đã vào ví
        admin(staff, "/escrows/" + escrow + "/unfreeze", null).andExpect(status().isOk());
        releaseJob.run();
        assertThat(escrowStatus(o.orderId())).isEqualTo("RELEASED");
        assertThat(wallet(o.vendor())).isGreaterThan(before);
    }

    @Test
    void onlyDisputeHandlersConfirmAndFinanceCanOnlyLook() throws Exception {
        One o = inTransit("VNPAY", 220_000, 1);
        carrierSays(o.orderId(), "lost", now());
        long id = claimId(o.orderId());
        String finance = staffToken("VIEW_FINANCE");
        adminGet(finance, "/carrier-claims?status=PENDING_REVIEW").andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.counts.PENDING_REVIEW").isNumber());
        // số trên tab theo cùng bộ lọc loại / hãng với danh sách
        int mine = jdbc.queryForObject("SELECT count(*) FROM carrier_claims WHERE status = 'PENDING_REVIEW' "
                + "AND kind = 'LOST_OUTBOUND' AND carrier_type = 'GHN'", Integer.class);
        adminGet(finance, "/carrier-claims?status=PENDING_REVIEW&kind=LOST_OUTBOUND&carrier=GHN").andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.counts.PENDING_REVIEW").value(mine))
                .andExpect(jsonPath("$.pagination.total_items").value(mine));
        adminGet(finance, "/carrier-claims?status=PENDING_REVIEW&carrier=GENIE_EXPRESS").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0))
                .andExpect(jsonPath("$.summary.counts.PENDING_REVIEW").value(0));
        claimAction(finance, id, "confirm", null).andExpect(status().isForbidden());
        adminGet(staffToken("VIEW_DASHBOARD"), "/carrier-claims").andExpect(status().isForbidden());
    }
}
