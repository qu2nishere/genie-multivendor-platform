// Email giao dịch của đơn: đặt hàng / hóa đơn điện tử, đơn mới cho shop, thanh toán thất bại, hủy / từ chối / hết hạn
// (UC-NOT-03; plan 2026-12-06 C11 J05.03, J06.02)
package com.genie.order.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.common.mail.MailTemplate;
import com.genie.order.reservation.application.ExpiredSessionSweeper;
import com.genie.support.FakeEmailSender;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class OrderMailIT extends BuyerOrderTestSupport {

    @Autowired
    private ExpiredSessionSweeper sweeper;

    private String email(long userId) {
        return jdbc.queryForObject("SELECT email FROM users WHERE id = ?", String.class, userId);
    }

    /** Thư gửi trên luồng riêng sau commit — chờ tối đa 5 giây. */
    private FakeEmailSender.SentMail awaitMail(long userId, MailTemplate template) throws InterruptedException {
        String to = email(userId);
        for (int i = 0; i < 100; i++) {
            Optional<FakeEmailSender.SentMail> m = mails.last(to, template);
            if (m.isPresent()) {
                return m.get();
            }
            Thread.sleep(50);
        }
        throw new AssertionError("Chưa có email " + template + " gửi tới người dùng " + userId);
    }

    private int emailRows(long userId, MailTemplate template) {
        return jdbc.queryForObject("SELECT count(*) FROM notifications WHERE user_id = ? AND channel = 'EMAIL'"
                + " AND template_key = ?", Integer.class, userId, template.name());
    }

    private long vendorOf(long variantId) {
        return jdbc.queryForObject("SELECT p.vendor_id FROM product_variants v JOIN products p ON p.id = v.product_id"
                + " WHERE v.id = ?", Long.class, variantId);
    }

    @Test
    @SuppressWarnings("unchecked")
    void codCheckoutEmailsReceiptToBuyerAndNewOrderToEachShop() throws Exception {
        Placed p = placeTwoShops("COD");

        FakeEmailSender.SentMail receipt = awaitMail(p.buyer(), MailTemplate.ORDER_PLACED);
        assertThat(receipt.variables()).containsEntry("paymentMethod", "COD").containsEntry("paidOnline", false);
        List<Map<String, Object>> orders = (List<Map<String, Object>>) receipt.variables().get("orders");
        assertThat(orders).hasSize(2);
        assertThat(orders.get(0).get("code").toString()).startsWith("TR-");
        // shop A: 2 món, shop B: 1 món — thứ tự đơn theo id, không cố định shop nào trước
        assertThat(orders).flatExtracting(o -> (List<Map<String, Object>>) o.get("items"))
                .extracting(it -> ((Number) it.get("quantity")).intValue()).containsExactlyInAnyOrder(2, 1);
        assertThat(receipt.variables().get("grandTotal").toString()).endsWith(" ₫");
        assertThat(receipt.variables().get("code").toString()).endsWith(" +1");

        for (long shop : List.of(vendorOf(p.a().variantId()), vendorOf(p.b().variantId()))) {
            FakeEmailSender.SentMail m = awaitMail(shop, MailTemplate.NEW_ORDER_FOR_VENDOR);
            assertThat(m.variables()).containsEntry("paymentMethod", "COD").containsKey("confirmBy");
        }
        assertThat(emailRows(p.buyer(), MailTemplate.ORDER_PLACED)).isEqualTo(1);
    }

    @Test
    void onlinePaymentSendsReceiptOnlyAfterIpnAndNeverTwice() throws Exception {
        Placed p = placeOneShop("VNPAY", 300_000);
        Thread.sleep(300);
        assertThat(emailRows(p.buyer(), MailTemplate.ORDER_PLACED)).as("chưa trả tiền").isZero();

        var callback = vnpayCallback(latestCode(p.sessionId()), p.amount(), true);
        ipn(callback).andExpect(status().isOk());
        FakeEmailSender.SentMail receipt = awaitMail(p.buyer(), MailTemplate.ORDER_PLACED);
        assertThat(receipt.variables()).containsEntry("paymentMethod", "VNPAY").containsEntry("paidOnline", true);
        awaitMail(vendorOf(p.a().variantId()), MailTemplate.NEW_ORDER_FOR_VENDOR);

        ipn(callback).andExpect(status().isOk());   // VNPay gửi lại IPN
        Thread.sleep(300);
        assertThat(emailRows(p.buyer(), MailTemplate.ORDER_PLACED)).isEqualTo(1);
        assertThat(emailRows(vendorOf(p.a().variantId()), MailTemplate.NEW_ORDER_FOR_VENDOR)).isEqualTo(1);
    }

    @Test
    void failedPaymentEmailsRetryLinkWithHoldTime() throws Exception {
        Placed p = placeOneShop("VNPAY", 250_000);
        ipn(vnpayCallback(latestCode(p.sessionId()), p.amount(), false)).andExpect(status().isOk());

        FakeEmailSender.SentMail m = awaitMail(p.buyer(), MailTemplate.PAYMENT_FAILED);
        assertThat(m.variables().get("retryUrl").toString()).endsWith("/checkout/result?session=" + p.sessionId());
        assertThat(m.variables().get("holdUntil").toString()).isNotBlank();
        assertThat(m.variables().get("code").toString()).startsWith("TR");
    }

    @Test
    void shopRejectionEmailsBuyerWithReason() throws Exception {
        One o = paidVnpay(180_000);
        mvc.perform(post("/api/v1/seller/orders/" + o.orderId() + "/reject")
                        .header("Authorization", "Bearer " + jwtService.issue(o.vendor(),
                                com.genie.common.domain.UserRole.VENDOR, 1L).token())
                        .contentType("application/json").content("{\"reason_code\":\"OUT_OF_STOCK\"}"))
                .andExpect(status().isOk());

        FakeEmailSender.SentMail m = awaitMail(o.buyer(), MailTemplate.ORDER_CANCELLED);
        assertThat(m.variables()).containsEntry("cancelledBy", "SHOP").containsEntry("reason", "Shop hết hàng thực tế")
                .containsEntry("forShop", false);
        String total = jdbc.queryForObject("SELECT CAST(grand_total AS BIGINT) FROM orders WHERE id = ?", Long.class,
                o.orderId()).toString();
        assertThat(m.variables().get("refundAmount").toString().replace(".", "")).isEqualTo(total + " ₫");   // đã trả online
        assertThat(emailRows(o.vendor(), MailTemplate.ORDER_CANCELLED)).as("shop tự từ chối — không báo lại").isZero();
    }

    @Test
    void customerCancellationEmailsBuyerAndShop() throws Exception {
        One o = cod(120_000);
        cancel(o.buyer(), o.orderId(), "CHANGE_ADDRESS", null).andExpect(status().isOk());

        FakeEmailSender.SentMail buyer = awaitMail(o.buyer(), MailTemplate.ORDER_CANCELLED);
        assertThat(buyer.variables()).containsEntry("cancelledBy", "CUSTOMER").containsEntry("reason", "Muốn đổi địa chỉ")
                .containsEntry("refundAmount", "");   // COD chưa trả tiền
        FakeEmailSender.SentMail shop = awaitMail(o.vendor(), MailTemplate.ORDER_CANCELLED);
        assertThat(shop.variables()).containsEntry("forShop", true);
    }

    @Test
    void expiredUnpaidSessionEmailsAutoCancellation() throws Exception {
        One o = pendingVnpay(90_000);
        clock.advance(Duration.ofMinutes(16));
        assertThat(sweeper.run()).isGreaterThanOrEqualTo(1);

        FakeEmailSender.SentMail m = awaitMail(o.buyer(), MailTemplate.ORDER_CANCELLED);
        assertThat(m.variables()).containsEntry("cancelledBy", "SYSTEM").containsEntry("reason", "Quá hạn thanh toán")
                .containsEntry("refundAmount", "");
    }
}
