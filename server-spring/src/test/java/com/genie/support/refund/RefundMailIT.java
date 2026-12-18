// Email chuỗi trả hàng / hoàn tiền: yêu cầu mới (shop), cập nhật (khách), phân xử (hai bên), đã hoàn tiền (khách)
// (UC-NOT-03; plan 2026-12-06 C11 J07.02)
package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.common.mail.MailTemplate;
import com.genie.support.FakeEmailSender;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RefundMailIT extends RefundTestSupport {

    private String email(long userId) {
        return jdbc.queryForObject("SELECT email FROM users WHERE id = ?", String.class, userId);
    }

    private List<FakeEmailSender.SentMail> awaitMails(long userId, MailTemplate template, int count)
            throws InterruptedException {
        String to = email(userId);
        for (int i = 0; i < 100; i++) {
            List<FakeEmailSender.SentMail> got = mails.sent().stream()
                    .filter(m -> m.to().equals(to) && m.template() == template).toList();
            if (got.size() >= count) {
                return got;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("Chưa đủ " + count + " email " + template + " tới người dùng " + userId);
    }

    private FakeEmailSender.SentMail awaitMail(long userId, MailTemplate template) throws InterruptedException {
        return awaitMails(userId, template, 1).get(0);
    }

    @Test
    void requestEvidenceApprovalAndRefundEmailEachStep() throws Exception {
        One o = deliveredOrder("VNPAY", 150_000, 2);
        long id = openRefund(o, "REFUND_ONLY", 1);

        FakeEmailSender.SentMail opened = awaitMail(o.vendor(), MailTemplate.REFUND_REQUEST_NEW);
        assertThat(opened.variables().get("deadline").toString()).isNotBlank();
        assertThat(opened.variables().get("amount").toString()).endsWith(" ₫");

        seller(o.vendor(), id, "request-evidence", "{\"message\":\"Quay rõ phần lỗi\"}").andExpect(status().isOk());
        FakeEmailSender.SentMail asked = awaitMail(o.buyer(), MailTemplate.REFUND_REQUEST_UPDATE);
        assertThat(asked.variables()).containsEntry("action", "EVIDENCE_REQUESTED");
        assertThat(asked.variables().get("message").toString()).contains("Quay rõ phần lỗi");

        me(o.buyer(), id, "evidence", "{\"evidence\":[{\"object_key\":\"" + upload(o.buyer(), "jpg") + "\"}]}")
                .andExpect(status().isOk());
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
        List<FakeEmailSender.SentMail> updates = awaitMails(o.buyer(), MailTemplate.REFUND_REQUEST_UPDATE, 2);
        assertThat(updates).extracting(m -> m.variables().get("action")).contains("APPROVED");

        FakeEmailSender.SentMail done = awaitMail(o.buyer(), MailTemplate.REFUND_COMPLETED);
        assertThat(done.variables()).containsEntry("method", "VNPAY_API");
        assertThat(done.variables().get("transactionRef").toString()).isNotBlank();
        assertThat(done.variables().get("refundedAt").toString()).isNotBlank();
        assertThat(done.variables().get("requestUrl").toString()).endsWith("/orders/" + o.orderId());
    }

    @Test
    void disputeDecisionIsEmailedToBothSides() throws Exception {
        String staff = staffToken("HANDLE_DISPUTE");
        One o = deliveredOrder("VNPAY", 110_000, 1);
        long id = openRefund(o, "REFUND_ONLY", 1);
        seller(o.vendor(), id, "reject", "{\"reason\":\"Không lỗi\"}").andExpect(status().isOk());
        me(o.buyer(), id, "escalate", null).andExpect(status().isOk());
        admin(staff, "/disputes/" + id + "/resolve", "{\"outcome\":\"DENY\",\"verdict\":\"Hàng nguyên vẹn\"}")
                .andExpect(status().isOk());

        FakeEmailSender.SentMail buyer = awaitMail(o.buyer(), MailTemplate.DISPUTE_RESULT);
        assertThat(buyer.variables()).containsEntry("outcome", "DENY").containsEntry("verdict", "Hàng nguyên vẹn")
                .containsEntry("forShop", false);
        FakeEmailSender.SentMail shop = awaitMail(o.vendor(), MailTemplate.DISPUTE_RESULT);
        assertThat(shop.variables()).containsEntry("forShop", true);
        Optional<FakeEmailSender.SentMail> refunded = mails.last(email(o.buyer()), MailTemplate.REFUND_COMPLETED);
        assertThat(refunded).as("bị bác — không hoàn tiền").isEmpty();
    }
}
