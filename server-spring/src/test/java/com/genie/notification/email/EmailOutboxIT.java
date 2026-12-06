// Outbox email: ghi trong transaction, gửi sau commit, gửi lại theo backoff, chống trùng, hộp thư không thấy dòng EMAIL
// (UC-NOT-03; plan 2026-12-06 C11 J02.03, J03.04)
package com.genie.notification.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.common.domain.UserRole;
import com.genie.common.mail.MailTemplate;
import com.genie.notification.NotificationTestSupport;
import com.genie.notification.email.application.EmailRetryJob;
import com.genie.notification.email.application.MailCommand;
import com.genie.notification.email.application.TransactionalMailer;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class EmailOutboxIT extends NotificationTestSupport {

    @Autowired
    TransactionalMailer mailer;

    @Autowired
    EmailRetryJob retryJob;

    /** CSDL test dùng chung: dòng EMAIL còn lượt của test khác không được lọt vào số đếm của job ở đây. */
    @BeforeEach
    void parkOtherEmails() {
        jdbc.update("UPDATE notifications SET next_attempt_at = NULL WHERE channel = 'EMAIL' AND next_attempt_at IS NOT NULL");
    }

    private Optional<Long> queueInTx(long userId, MailTemplate template, Object refId) {
        return tx.execute(s -> mailer.queue(MailCommand.of(userId, template, Map.of("code", "TR-" + refId), "ORDER", refId)));
    }

    private Map<String, Object> row(long id) {
        return jdbc.queryForMap("SELECT * FROM notifications WHERE id = ?", id);
    }

    private String email(long userId) {
        return jdbc.queryForObject("SELECT email FROM users WHERE id = ?", String.class, userId);
    }

    private static void await(Supplier<Boolean> condition, String what) throws InterruptedException {
        for (int i = 0; i < 100; i++) {
            if (Boolean.TRUE.equals(condition.get())) {
                return;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("Hết giờ chờ: " + what);
    }

    private void awaitRow(long id, String deliveryStatus, int retryCount) throws InterruptedException {
        await(() -> {
            Map<String, Object> r = row(id);
            return deliveryStatus.equals(r.get("delivery_status")) && Integer.valueOf(retryCount).equals(r.get("retry_count"))
                    && !(r.get("next_attempt_at") != null && "FAILED".equals(deliveryStatus) && r.get("last_error") == null);
        }, "email #" + id + " " + deliveryStatus + " / " + retryCount);
    }

    @Test
    void queueOutsideTransactionIsAProgrammingError() {
        long u = customer();
        assertThatThrownBy(() -> mailer.queue(MailCommand.of(u, MailTemplate.ORDER_PLACED, Map.of(), "ORDER", 1)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rolledBackBusinessTransactionSendsNothing() throws Exception {
        long u = customer();
        tx.executeWithoutResult(s -> {
            assertThat(mailer.queue(MailCommand.of(u, MailTemplate.ORDER_PLACED, Map.of("code", "X"), "ORDER", 1)))
                    .isPresent();
            s.setRollbackOnly();
        });
        Thread.sleep(300);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE user_id = ? AND channel = 'EMAIL'",
                Integer.class, u)).isZero();
        assertThat(mails.sent()).isEmpty();
    }

    @Test
    void committedEmailIsSentAfterCommitAndLogged() throws Exception {
        long u = customer();
        long id = queueInTx(u, MailTemplate.ORDER_PLACED, 7001).orElseThrow();

        awaitRow(id, "SENT", 0);
        Map<String, Object> r = row(id);
        assertThat(r.get("channel")).isEqualTo("EMAIL");
        assertThat(r.get("type")).isEqualTo("ORDER_STATUS_CHANGED");
        assertThat(r.get("template_key")).isEqualTo("ORDER_PLACED");
        assertThat(r.get("recipient_email")).isEqualTo(email(u));
        assertThat(r.get("title")).isEqualTo("Genie Shop đã nhận đơn hàng TR-7001");
        assertThat(r.get("sent_at")).isNotNull();
        assertThat(r.get("next_attempt_at")).isNull();
        assertThat(r.get("dedupe_key")).isEqualTo("ORDER_PLACED:ORDER:7001");
        var mail = mails.last(email(u), MailTemplate.ORDER_PLACED).orElseThrow();
        assertThat(mail.variables()).containsEntry("code", "TR-7001").containsEntry("name", "Người dùng test");
        assertThat(mail.locale().getLanguage()).isEqualTo("vi");
    }

    @Test
    void failedEmailIsRetriedOnBackoffScheduleThenSent() throws Exception {
        long u = customer();
        mails.failNext(2);
        long id = queueInTx(u, MailTemplate.ORDER_PLACED, 7002).orElseThrow();

        awaitRow(id, "FAILED", 1);
        assertThat(row(id).get("last_error").toString()).contains("SMTP giả lập lỗi");
        assertThat(retryJob.runOnce()).as("chưa tới hạn 1 phút").isZero();

        clock.advance(Duration.ofMinutes(1));
        retryJob.runOnce();
        awaitRow(id, "FAILED", 2);
        clock.advance(Duration.ofMinutes(4));
        assertThat(retryJob.runOnce()).as("lần 2 chờ 5 phút").isZero();

        clock.advance(Duration.ofMinutes(1));
        retryJob.runOnce();
        awaitRow(id, "SENT", 2);
        assertThat(row(id).get("last_error")).isNull();
        assertThat(mails.sent()).hasSize(1);
        assertThat(mails.attempts()).isEqualTo(3);
    }

    @Test
    void givesUpAfterThreeRetries() throws Exception {
        long u = customer();
        mails.failAlways();
        long id = queueInTx(u, MailTemplate.REFUND_COMPLETED, 7003).orElseThrow();
        awaitRow(id, "FAILED", 1);
        for (Duration d : List.of(Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(25))) {
            clock.advance(d);
            assertThat(retryJob.runOnce()).isEqualTo(1);
        }
        Map<String, Object> r = row(id);
        assertThat(r.get("delivery_status")).isEqualTo("FAILED");
        assertThat(r.get("retry_count")).isEqualTo(4);
        assertThat(r.get("next_attempt_at")).isNull();

        clock.advance(Duration.ofHours(2));
        assertThat(retryJob.runOnce()).isZero();
        assertThat(mails.attempts()).isEqualTo(4);   // 1 lần đầu + 3 lần gửi lại
    }

    @Test
    void emailAbandonedMidSendIsPickedUpAfterLease() throws Exception {
        long u = customer();
        // Giả lập máy tắt ngay sau khi đã "thuê" dòng: PENDING, hạn thuê 2 phút nữa
        long id = jdbc.queryForObject("""
                INSERT INTO notifications (user_id, type, title, channel, delivery_status, retry_count, is_read, created_at,
                                           template_key, recipient_email, locale, next_attempt_at, metadata_json)
                VALUES (?, 'ORDER_STATUS_CHANGED', 'Đơn', 'EMAIL', 'PENDING', 0, FALSE, CAST(? AS TIMESTAMPTZ),
                        'ORDER_CANCELLED', ?, 'vi', CAST(? AS TIMESTAMPTZ) + INTERVAL '2 minutes',
                        CAST('{"code":"TR-1","cancelledBy":"SYSTEM"}' AS JSONB)) RETURNING id""",
                Long.class, u, START, email(u), START);
        assertThat(retryJob.runOnce()).isZero();

        clock.advance(Duration.ofMinutes(2));
        assertThat(retryJob.runOnce()).isEqualTo(1);
        assertThat(row(id).get("delivery_status")).isEqualTo("SENT");
        assertThat(mails.last(email(u), MailTemplate.ORDER_CANCELLED)).isPresent();
    }

    @Test
    void oneTimeEmailsAreNotDuplicatedAndRepeatableOnesAreThrottled() throws Exception {
        long u = customer();
        assertThat(queueInTx(u, MailTemplate.ORDER_PLACED, 7004)).isPresent();
        assertThat(queueInTx(u, MailTemplate.ORDER_PLACED, 7004)).as("IPN gửi lại").isEmpty();

        assertThat(queueInTx(u, MailTemplate.PAYMENT_FAILED, 7005)).isPresent();
        assertThat(queueInTx(u, MailTemplate.PAYMENT_FAILED, 7005)).as("trong 10 phút").isEmpty();
        clock.advance(Duration.ofMinutes(11));
        assertThat(queueInTx(u, MailTemplate.PAYMENT_FAILED, 7005)).isPresent();

        await(() -> jdbc.queryForObject("SELECT count(*) FROM notifications WHERE user_id = ? AND channel = 'EMAIL'"
                + " AND delivery_status = 'SENT'", Integer.class, u) == 3, "3 email đã gửi");
        assertThat(mails.sent()).hasSize(3);
    }

    @Test
    void deletedAccountsGetNoEmail() {
        long u = customer();
        jdbc.update("UPDATE users SET status = 'ANONYMIZED' WHERE id = ?", u);
        assertThat(queueInTx(u, MailTemplate.ORDER_PLACED, 7006)).isEmpty();
    }

    @Test
    void englishUsersGetEnglishEmails() throws Exception {
        long u = customer();
        jdbc.update("UPDATE customer_profiles SET preferred_language = 'en' WHERE user_id = ?", u);
        long id = queueInTx(u, MailTemplate.ORDER_PLACED, 7007).orElseThrow();
        awaitRow(id, "SENT", 0);
        assertThat(row(id).get("title")).isEqualTo("We received your Genie Shop order TR-7007");
        assertThat(mails.last(email(u), MailTemplate.ORDER_PLACED).orElseThrow().locale().getLanguage()).isEqualTo("en");
    }

    @Test
    void inAppInboxIgnoresEmailRows() throws Exception {
        long u = customerCreatedAt("2026-01-01T00:00:00Z");
        mails.failAlways();   // dòng EMAIL nằm lại FAILED / chưa đọc
        long emailId = queueInTx(u, MailTemplate.ORDER_PLACED, 7008).orElseThrow();
        awaitRow(emailId, "FAILED", 1);
        long inApp = insertPersonal(u, "ORDER_STATUS_CHANGED", "Đơn đã giao", "2026-06-01T10:00:00Z", false);

        String body = mvc.perform(get("/api/v1/me/notifications").header(HttpHeaders.AUTHORIZATION, auth(u, UserRole.CUSTOMER)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<String> ids = JsonPath.read(body, "$.data[*].id");
        assertThat(ids).containsExactly("ntf_" + inApp);
        assertThat((Integer) JsonPath.read(body, "$.summary.unread_count")).isEqualTo(1);

        mvc.perform(patch("/api/v1/me/notifications/ntf_" + emailId).header(HttpHeaders.AUTHORIZATION, auth(u, UserRole.CUSTOMER))
                .contentType(MediaType.APPLICATION_JSON).content("{\"is_read\":true}")).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/me/notifications/mark-all-read").header(HttpHeaders.AUTHORIZATION, auth(u, UserRole.CUSTOMER)))
                .andExpect(status().is2xxSuccessful());
        assertThat(row(emailId).get("is_read")).isEqualTo(false);
        assertThat(row(inApp).get("is_read")).isEqualTo(true);
    }

    @Test
    void concurrentRetryRunsSendEachEmailOnce() throws Exception {
        long u = customer();
        String to = email(u);
        for (int i = 0; i < 30; i++) {
            jdbc.update("""
                    INSERT INTO notifications (user_id, type, title, channel, delivery_status, retry_count, is_read,
                                               created_at, template_key, recipient_email, locale, next_attempt_at,
                                               metadata_json)
                    VALUES (?, 'PAYMENT_FAILED', 'Thanh toán', 'EMAIL', 'FAILED', 1, FALSE, CAST(? AS TIMESTAMPTZ),
                            'PAYMENT_FAILED', ?, 'vi', CAST(? AS TIMESTAMPTZ),
                            CAST('{"code":"TR9","amount":"1 ₫","method":"VNPAY"}' AS JSONB))""",
                    u, START, to, START);
        }
        ExecutorService pool = Executors.newFixedThreadPool(3);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> runs = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            runs.add(pool.submit(() -> {
                go.await();
                return retryJob.runOnce();
            }));
        }
        go.countDown();
        int total = 0;
        for (Future<Integer> f : runs) {
            total += f.get();
        }
        pool.shutdown();
        assertThat(total).isEqualTo(30);
        assertThat(mails.sent()).hasSize(30);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE user_id = ? AND channel = 'EMAIL'"
                + " AND delivery_status = 'SENT'", Integer.class, u)).isEqualTo(30);
    }
}
