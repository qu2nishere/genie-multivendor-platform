package com.genie.support.lost;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.shipping.shipment.application.CarrierWebhookService;
import com.genie.shipping.shipment.domain.CarrierType;
import com.genie.support.lost.application.LostParcelReminderJob;
import com.genie.support.refund.RefundTestSupport;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** Hàng khách trả bị mất trên đường về shop, nhắc việc, hiển thị cho khách (policy 10.6; plan sửa sổ cái L04). */
class LostReturnIT extends RefundTestSupport {

    @Autowired
    CarrierWebhookService carrier;

    @Autowired
    LostParcelReminderJob reminders;

    Map<String, Object> returnShipment(long rrId) {
        return jdbc.queryForMap("SELECT * FROM shipment_trackings WHERE refund_request_id = ? AND direction = 'RETURN'",
                rrId);
    }

    void carrierSaysOnReturn(long rrId, String raw) {
        Map<String, Object> s = returnShipment(rrId);
        carrier.apply(CarrierType.valueOf((String) s.get("carrier_type")), (String) s.get("tracking_code"), raw, now(),
                "Kho", raw);
    }

    Map<String, Object> claimOf(long orderId) {
        return jdbc.queryForMap("SELECT * FROM carrier_claims WHERE order_id = ? ORDER BY id DESC LIMIT 1", orderId);
    }

    ResultActions confirm(String token, long claimId) throws Exception {
        return mvc.perform(post("/api/v1/admin/carrier-claims/" + claimId + "/confirm")
                .header(HttpHeaders.AUTHORIZATION, token).header("Idempotency-Key", "c-" + claimId)
                .contentType(MediaType.APPLICATION_JSON));
    }

    /** Khách trả toàn bộ vì hàng lỗi (lỗi shop), shop đồng ý nhận lại hàng → chờ hàng hoàn. */
    long awaitingReturn(One o) throws Exception {
        long id = openRefund(o, "RETURN_AND_REFUND", 1);
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_WITH_RETURN\"}").andExpect(status().isOk());
        assertThat(rrStatus(id)).isEqualTo("AWAITING_RETURN_SHIPMENT");
        return id;
    }

    @Test
    void parcelLostOnTheWayBackIsACarrierFaultAndTheShopKeepsItsMoney() throws Exception {
        One o = deliveredOrder("VNPAY", 500_000, 1);
        long rr = awaitingReturn(o);
        int stock = stockOf(o.variantId());

        carrierSaysOnReturn(rr, "lost");   // lỡ webhook lấy hàng, hãng báo mất luôn
        Map<String, Object> claim = claimOf(o.orderId());
        assertThat(claim.get("kind")).isEqualTo("LOST_RETURN");
        assertThat(claim.get("status")).isEqualTo("PENDING_REVIEW");
        assertThat(rr(rr).get("return_shipped_at")).isNotNull();

        clock.advance(Duration.ofDays(8));
        deadlines.run();   // không đóng yêu cầu vì "khách không gửi hàng" (L04.02)
        assertThat(rrStatus(rr)).isEqualTo("AWAITING_RETURN_SHIPMENT");

        String staff = staffToken("HANDLE_DISPUTE");   // sau khi tua đồng hồ (JWT 15 phút)
        BigDecimal before = wallet(o.vendor());
        confirm(staff, ((Number) claim.get("id")).longValue()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OPEN"));
        assertThat(rrStatus(rr)).isEqualTo("REFUNDED");
        assertThat(rr(rr).get("at_fault_party")).isEqualTo("CARRIER");
        assertThat(((BigDecimal) rr(rr).get("return_shipping_fee")).signum()).isZero();   // shop không chịu ship về
        long cash = ((BigDecimal) rr(rr).get("refund_amount")).longValue();
        assertThat(cash).isEqualTo(grandTotal(o.orderId()));                          // trả hết → hoàn cả ship
        assertThat(ledger("TRRF" + rr, "CARRIER_CLAIM_RECEIVABLE", false)).isEqualTo(cash);
        assertLedgerBalanced("TRRF" + rr);
        assertThat(((BigDecimal) claimOf(o.orderId()).get("advanced_amount")).longValue()).isEqualTo(cash);
        assertThat(stockOf(o.variantId())).isEqualTo(stock);   // hàng mất, không nhập kho
        assertThat(orderStatus(o.orderId())).isEqualTo("REFUNDED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("RELEASED");
        assertThat(wallet(o.vendor())).isEqualByComparingTo(before.add(new BigDecimal("475000")));
        Map<String, Object> mail = jdbc.queryForMap("SELECT metadata_json ->> 'amount' AS amount, "
                + "metadata_json ->> 'returnLeg' AS return_leg FROM notifications WHERE user_id = ? "
                + "AND template_key = 'LOST_PARCEL_SHOP'", o.vendor());   // đúng một thư, đúng số tiền
        assertThat(mail).containsEntry("amount", "475.000 ₫").containsEntry("return_leg", "true");
    }

    @Test
    void remindersFireOncePerMilestone() throws Exception {
        One o = deliveredOrder("VIETQR", 120_000, 1);
        long rr = awaitingReturn(o);
        carrierSaysOnReturn(rr, "lost");
        long claim = ((Number) claimOf(o.orderId()).get("id")).longValue();
        String title = "%Hàng thất lạc chờ xác minh quá%";
        int base = jdbc.queryForObject("SELECT count(*) FROM admin_notifications WHERE title LIKE ?", Integer.class, title);

        jdbc.update("UPDATE carrier_claims SET created_at = now() - interval '25 hours' WHERE id = ?", claim);
        reminders.run();
        reminders.run();
        assertThat(claimOf(o.orderId()).get("reminders_sent")).isEqualTo(1);
        jdbc.update("UPDATE carrier_claims SET created_at = now() - interval '49 hours' WHERE id = ?", claim);
        reminders.run();
        reminders.run();
        assertThat(claimOf(o.orderId()).get("reminders_sent")).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM admin_notifications WHERE title LIKE ? AND content LIKE ?",
                Integer.class, title, "%#" + claim + " %")).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM admin_notifications WHERE title LIKE ?", Integer.class, title))
                .isGreaterThanOrEqualTo(base + 2);
    }

    @Test
    void buyerAndShopSeeTheLostParcelStatus() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VNPAY", 130_000, 1);
        // đưa đơn về đang giao để mô phỏng mất chiều đi
        jdbc.update("UPDATE orders SET status = 'DELIVERING', delivered_at = NULL WHERE id = ?", o.orderId());
        jdbc.update("UPDATE shipment_trackings SET status = 'IN_TRANSIT' WHERE order_id = ?", o.orderId());
        carrier.apply(CarrierType.GHN, "GHN" + o.orderId(), "lost", now(), "Kho", "lost");
        orderDetail(o.buyer(), o.orderId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lost_parcel.status").value("VERIFYING"));
        confirm(staff, ((Number) claimOf(o.orderId()).get("id")).longValue()).andExpect(status().isOk());
        orderDetail(o.buyer(), o.orderId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lost_parcel.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.data.cancel_reason").value("CARRIER_LOST"));
        adminGet(staffToken("HANDLE_DISPUTE"), "/queues").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.carrier_claims_pending").isNumber());
    }
}
