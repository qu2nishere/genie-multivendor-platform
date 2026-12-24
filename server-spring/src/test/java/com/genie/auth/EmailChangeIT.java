package com.genie.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.genie.auth.profile.domain.User;
import com.genie.common.domain.UserRole;
import com.genie.common.mail.MailTemplate;
import com.genie.common.security.JwtService;
import com.genie.support.FakeEmailSender;
import com.genie.support.IntegrationTestBase;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

/** UC-AUTH-08 — đổi email đăng nhập (plan 2026-12-23 N02, API_SPEC 3.2). */
class EmailChangeIT extends IntegrationTestBase {

    @Autowired
    JwtService jwt;

    private MvcResult request(String token, String newEmail) throws Exception {
        return mvc.perform(post("/api/v1/me/email-change-requests").header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content("{\"new_email\":\"" + newEmail + "\"}")).andReturn();
    }

    private MvcResult confirm(String token, String challengeId, String otp) throws Exception {
        return mvc.perform(post("/api/v1/me/email-change-requests/" + challengeId + "/confirm")
                .header(HttpHeaders.AUTHORIZATION, bearer(token)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"otp\":\"" + otp + "\"}")).andReturn();
    }

    private static int status(MvcResult r) {
        return r.getResponse().getStatus();
    }

    private static String wrongOf(String code) {
        return code.equals("000000") ? "111111" : "000000";
    }

    @Test
    void changesEmailSignsOutOtherDevicesAndWarnsOldAddress() throws Exception {
        String oldEmail = uniqueEmail();
        String newEmail = uniqueEmail();
        User user = createCustomer(oldEmail, PASSWORD);
        MvcResult phone = login(oldEmail, PASSWORD);
        MvcResult laptop = login(oldEmail, PASSWORD);
        String token = accessTokenOf(laptop);

        MvcResult sent = request(token, " " + newEmail);
        assertThat(status(sent)).isEqualTo(422);   // có khoảng trắng đầu: không phải email hợp lệ
        sent = request(token, newEmail.toUpperCase());
        assertThat(status(sent)).isEqualTo(202);
        assertThat(json(sent, "$.data.purpose")).isEqualTo("EMAIL_CHANGE");
        assertThat(json(sent, "$.data.email_masked")).endsWith(newEmail.substring(newEmail.indexOf('@')));

        // chưa xác nhận thì email cũ vẫn dùng được
        assertThat(userRepository.findById(user.getId()).orElseThrow().getEmail()).isEqualTo(oldEmail);

        MvcResult done = confirm(token, json(sent, "$.data.challenge_id"), mails.lastOtp(newEmail));
        assertThat(status(done)).isEqualTo(200);
        assertThat(json(done, "$.data.email")).isEqualTo(newEmail);
        assertThat(json(done, "$.data.email_verified")).isEqualTo("true");

        assertThat(status(login(oldEmail, PASSWORD))).isEqualTo(401);
        assertThat(status(login(newEmail, PASSWORD))).isEqualTo(201);
        assertThat(status(mvc.perform(post("/api/v1/auth/sessions/refresh").cookie(refreshCookieOf(phone))).andReturn()))
                .isEqualTo(401);
        assertThat(status(mvc.perform(post("/api/v1/auth/sessions/refresh").cookie(refreshCookieOf(laptop))).andReturn()))
                .isLessThan(300);   // thiết bị đang dùng không bị đăng xuất

        FakeEmailSender.SentMail warning = waitForMail(oldEmail);
        assertThat(warning.variables()).containsEntry("email", oldEmail).containsEntry("name", "Người dùng test");
        assertThat((String) warning.variables().get("newEmail")).contains("****").isNotEqualTo(newEmail);

        String log = jdbc.queryForObject("SELECT details FROM system_logs WHERE action_type = 'EMAIL_CHANGED'"
                + " AND user_id = ?", String.class, user.getId());
        assertThat(log).contains("****").doesNotContain(oldEmail).doesNotContain(newEmail);
    }

    @Test
    void rejectsSameTakenAndPasswordlessBeforeSendingAnything() throws Exception {
        String mine = uniqueEmail();
        String taken = uniqueEmail();
        createCustomer(mine, PASSWORD);
        createCustomer(taken, PASSWORD);
        String token = accessTokenOf(login(mine, PASSWORD));

        assertThat(json(request(token, mine.toUpperCase()), "$.code")).isEqualTo("GNE-AUTH-4224");
        assertThat(json(request(token, taken.toUpperCase()), "$.code")).isEqualTo("GNE-AUTH-4094");
        assertThat(json(request(token, "khong-phai-email"), "$.code")).isEqualTo("GNE-VAL-4220");
        assertThat(json(request(token, ""), "$.code")).isEqualTo("GNE-VAL-4220");

        User google = createCustomer(uniqueEmail(), null);
        String target = uniqueEmail();
        assertThat(json(request(jwt.issue(google.getId(), UserRole.CUSTOMER, 1L).token(), target), "$.code"))
                .isEqualTo("GNE-AUTH-4095");
        assertThat(mails.sent()).noneMatch(m -> m.to().equals(taken) || m.to().equals(target));
    }

    @Test
    void guestCannotRequestAndStaffEmailIsManagedByAdmin() throws Exception {
        assertThat(status(mvc.perform(post("/api/v1/me/email-change-requests").contentType(MediaType.APPLICATION_JSON)
                .content("{\"new_email\":\"a@b.vn\"}")).andReturn())).isEqualTo(401);

        User staff = User.newStaff(uniqueEmail());
        staff.activateStaff(passwordEncoder.encode(PASSWORD), java.time.OffsetDateTime.now(clock));
        staff = userRepository.saveAndFlush(staff);
        MvcResult r = request(jwt.issue(staff.getId(), UserRole.STAFF, 1L).token(), uniqueEmail());
        assertThat(status(r)).isEqualTo(403);
    }

    @Test
    void wrongCodeCountsDownThenCancels() throws Exception {
        String email = uniqueEmail();
        String next = uniqueEmail();
        createCustomer(email, PASSWORD);
        String token = accessTokenOf(login(email, PASSWORD));
        String id = json(request(token, next), "$.data.challenge_id");
        String right = mails.lastOtp(next);

        for (int i = 1; i <= 4; i++) {
            MvcResult r = confirm(token, id, wrongOf(right));
            assertThat(json(r, "$.code")).isEqualTo("GNE-AUTH-4222");
            assertThat(json(r, "$.details.remaining_attempts")).isEqualTo(String.valueOf(5 - i));
        }
        assertThat(json(confirm(token, id, wrongOf(right)), "$.code")).isEqualTo("GNE-AUTH-4221");
        assertThat(json(confirm(token, id, right), "$.code")).isEqualTo("GNE-AUTH-4101");   // đã hủy
        assertThat(status(login(email, PASSWORD))).isEqualTo(201);
    }

    @Test
    void expiredCodeAndCodeOfSomeoneElseDoNothing() throws Exception {
        String mine = uniqueEmail();
        String other = uniqueEmail();
        String next = uniqueEmail();
        createCustomer(mine, PASSWORD);
        User stranger = createCustomer(other, PASSWORD);
        String token = accessTokenOf(login(mine, PASSWORD));
        String id = json(request(token, next), "$.data.challenge_id");
        String code = mails.lastOtp(next);

        assertThat(json(confirm(accessTokenOf(login(other, PASSWORD)), id, code), "$.code")).isEqualTo("GNE-AUTH-4101");
        assertThat(userRepository.findById(stranger.getId()).orElseThrow().getEmail()).isEqualTo(other);

        redis.delete(redis.keys("*" + id + "*"));   // hết 5 phút: Redis tự xóa
        assertThat(json(confirm(token, id, code), "$.code")).isEqualTo("GNE-AUTH-4101");
        assertThat(status(login(mine, PASSWORD))).isEqualTo(201);
    }

    @Test
    void codeWorksOnlyOnceAndResendIsLimited() throws Exception {
        String mine = uniqueEmail();
        String next = uniqueEmail();
        createCustomer(mine, PASSWORD);
        String token = accessTokenOf(login(mine, PASSWORD));
        String id = json(request(token, next), "$.data.challenge_id");
        assertThat(status(request(token, next))).isEqualTo(429);   // 60 giây mới gửi lại được

        String code = mails.lastOtp(next);
        assertThat(status(confirm(token, id, code))).isEqualTo(200);
        assertThat(json(confirm(token, id, code), "$.code")).isEqualTo("GNE-AUTH-4101");
    }

    @Test
    void twoPeopleRacingForOneEmailOnlyOneWins() throws Exception {
        String wanted = uniqueEmail();
        String tokenA = accessTokenOf(loginNew());
        String tokenB = accessTokenOf(loginNew());
        String idA = json(request(tokenA, wanted), "$.data.challenge_id");
        String codeA = mails.lastOtp(wanted);
        redis.delete("rl:otp:" + wanted);
        // Mã đang sống của A bị thay khi B xin cùng email; dựng lại hai mã cùng sống bằng cách bỏ con trỏ "đang dùng"
        redis.delete(redis.keys("*active*" + wanted + "*"));
        String idB = json(request(tokenB, wanted), "$.data.challenge_id");
        String codeB = mails.lastOtp(wanted);

        CountDownLatch go = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Callable<MvcResult> a = () -> { go.await(); return confirm(tokenA, idA, codeA); };
            Callable<MvcResult> b = () -> { go.await(); return confirm(tokenB, idB, codeB); };
            List<Future<MvcResult>> both = List.of(pool.submit(a), pool.submit(b));
            go.countDown();
            List<Integer> codes = List.of(status(both.get(0).get()), status(both.get(1).get()));
            assertThat(codes).containsExactlyInAnyOrder(200, 409);
            MvcResult loser = status(both.get(0).get()) == 409 ? both.get(0).get() : both.get(1).get();
            assertThat(json(loser, "$.code")).isEqualTo("GNE-AUTH-4094");
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE lower(email) = ?", Integer.class, wanted)).isOne();
    }

    @Test
    void oldMailboxCannotTakeTheAccountBack() throws Exception {
        String mine = uniqueEmail();
        String next = uniqueEmail();
        createCustomer(mine, PASSWORD);
        String token = accessTokenOf(login(mine, PASSWORD));

        // Người giữ hộp thư cũ đã xin mã đặt lại mật khẩu và đổi được sang vé đặt lại
        MvcResult reset = sendReset(mine);
        String ticket = json(verifyReset(json(reset, "$.data.challenge_id"), mails.lastOtp(mine)), "$.data.reset_token");
        redis.delete("rl:otp:" + mine);
        MvcResult second = sendReset(mine);
        String secondCode = mails.lastOtp(mine);

        String id = json(request(token, next), "$.data.challenge_id");
        assertThat(status(confirm(token, id, mails.lastOtp(next)))).isEqualTo(200);

        MvcResult byTicket = mvc.perform(post("/api/v1/auth/password-resets").contentType(MediaType.APPLICATION_JSON)
                .content("{\"reset_token\":\"" + ticket + "\",\"new_password\":\"Stolen@2026\"}")).andReturn();
        assertThat(status(byTicket)).isEqualTo(410);
        assertThat(status(verifyReset(json(second, "$.data.challenge_id"), secondCode))).isEqualTo(410);
        assertThat(status(login(next, PASSWORD))).isEqualTo(201);
    }

    @Test
    void waitingMailFollowsTheNewAddressButHistoryStays() throws Exception {
        String mine = uniqueEmail();
        String next = uniqueEmail();
        long userId = createCustomer(mine, PASSWORD).getId();
        long waiting = mailRow(userId, mine, "PENDING", true);
        long sent = mailRow(userId, mine, "SENT", false);
        String token = accessTokenOf(login(mine, PASSWORD));
        String id = json(request(token, next), "$.data.challenge_id");
        assertThat(status(confirm(token, id, mails.lastOtp(next)))).isEqualTo(200);

        assertThat(recipientOf(waiting)).isEqualTo(next);
        assertThat(recipientOf(sent)).isEqualTo(mine);
    }

    @Test
    void googleLinkSurvivesTheChange() throws Exception {
        String mine = uniqueEmail();
        User user = createCustomer(mine, PASSWORD);
        user.linkIdentity("google", "sub-" + user.getId());
        userRepository.saveAndFlush(user);
        String next = uniqueEmail();
        String token = accessTokenOf(login(mine, PASSWORD));
        String id = json(request(token, next), "$.data.challenge_id");
        assertThat(status(confirm(token, id, mails.lastOtp(next)))).isEqualTo(200);
        User after = userRepository.findByOauthProviderAndOauthProviderId("google", "sub-" + user.getId()).orElseThrow();
        assertThat(after.getEmail()).isEqualTo(next);
    }

    private MvcResult loginNew() throws Exception {
        String email = uniqueEmail();
        createCustomer(email, PASSWORD);
        return login(email, PASSWORD);
    }

    private MvcResult sendReset(String email) throws Exception {
        return mvc.perform(post("/api/v1/auth/otp-challenges").contentType(MediaType.APPLICATION_JSON)
                .content("{\"purpose\":\"PASSWORD_RESET\",\"email\":\"" + email + "\"}")).andReturn();
    }

    private MvcResult verifyReset(String id, String code) throws Exception {
        return mvc.perform(post("/api/v1/auth/otp-challenges/" + id + "/verify").contentType(MediaType.APPLICATION_JSON)
                .content("{\"otp\":\"" + code + "\"}")).andReturn();
    }

    /** Dòng thư trong hàng chờ; giờ gửi đặt xa để bộ gửi thư không lấy mất giữa chừng. */
    private long mailRow(long userId, String to, String status, boolean waiting) {
        return jdbc.queryForObject("INSERT INTO notifications (user_id, type, title, channel, delivery_status, retry_count,"
                + " is_read, created_at, template_key, recipient_email, locale, next_attempt_at)"
                + " VALUES (?, 'SYSTEM_ALERT', 'Thư thử', 'EMAIL', ?, 0, FALSE, now(), 'ACCOUNT_REACTIVATED', ?, 'vi',"
                + " CASE WHEN ? THEN now() + interval '30 days' END) RETURNING id", Long.class, userId, status, to, waiting);
    }

    private String recipientOf(long id) {
        return jdbc.queryForObject("SELECT recipient_email FROM notifications WHERE id = ?", String.class, id);
    }

    /** Thư báo gửi nền sau commit ({@code @Async}) — chờ tối đa 5 giây. */
    private FakeEmailSender.SentMail waitForMail(String to) throws InterruptedException {
        for (int i = 0; i < 50; i++) {
            var mail = mails.last(to, MailTemplate.EMAIL_CHANGED);
            if (mail.isPresent()) {
                return mail.get();
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Chưa có thư báo đổi email gửi tới " + to);
    }
}
