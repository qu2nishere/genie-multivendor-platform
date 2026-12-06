package com.genie.payment.wallet;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.common.domain.UserRole;
import com.genie.payment.PaymentTestSupport;
import com.genie.payment.escrow.application.EscrowFacade;
import com.genie.payment.wallet.application.WalletPoster;
import com.genie.payment.wallet.domain.WalletReferenceType;
import com.genie.payment.wallet.domain.WalletTransactionType;
import com.genie.support.OrderTestData;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Tiện ích chung cho IT chuỗi C9 (ví & rút tiền — plan C9 I02.04, I03.04, I04.04). */
public abstract class WalletTestSupport extends PaymentTestSupport {

    private static final AtomicLong SEPAY_ID = new AtomicLong(System.nanoTime() % 1_000_000_000L * 10 + 7);

    @Autowired
    protected WalletPoster walletPoster;

    @Autowired
    protected EscrowFacade escrowFacade;

    @Autowired
    protected PlatformTransactionManager txManager;

    protected TransactionTemplate tx() {
        return new TransactionTemplate(txManager);
    }

    /** Shop {@code VERIFIED} có tài khoản nhận tiền đã xác minh (Vietcombank 0071000006712 · DANG QUOC HUY). */
    protected long payoutShop() {
        long vendor = data.shop();
        jdbc.update("UPDATE vendor_profiles SET payout_bank_name = 'Vietcombank', payout_bank_account_number = '0071000006712', "
                + "payout_bank_account_name = 'DANG QUOC HUY', payout_account_verified_at = now() WHERE user_id = ?", vendor);
        return vendor;
    }

    /** Nạp ví shop qua cửa ghi ví chuẩn (điều chỉnh tăng) — số dư khả dụng = {@code amount}. */
    protected void fund(long vendor, long amount) {
        tx().executeWithoutResult(s -> walletPoster.credit(vendor, BigDecimal.valueOf(amount).setScale(2),
                WalletTransactionType.CREDIT_ADJUSTMENT, WalletReferenceType.ADJUSTMENT, "TEST-FUND", "nạp ví test"));
    }

    protected String vendorToken(long vendor) {
        return "Bearer " + jwtService.issue(vendor, UserRole.VENDOR, 1L).token();
    }

    /** Nhân viên với các mã quyền cho trước (khuôn {@code AdminLedgerIT}). */
    protected String staff(String... permissions) {
        long id = customer();
        jdbc.update("UPDATE users SET role = 'STAFF' WHERE id = ?", id);
        jdbc.update("INSERT INTO admin_profiles (user_id, full_name, is_active_moderator, staff_title, created_at, updated_at) "
                + "VALUES (?, 'Kế toán test', FALSE, NULL, now(), now())", id);
        Long admin = jdbc.queryForObject("SELECT id FROM users WHERE email = 'yen.dh@genie.example'", Long.class);
        for (String p : permissions) {
            jdbc.update("INSERT INTO staff_permissions (staff_user_id, permission, granted_by_admin_id, granted_at) "
                    + "VALUES (?, ?, ?, now())", id, p, admin);
        }
        return "Bearer " + jwtService.issue(id, UserRole.STAFF, 1L).token();
    }

    protected long staffIdOf(String token) {
        return jwtService.parse(token.substring("Bearer ".length())).id();
    }

    protected String emailOf(long userId) {
        return jdbc.queryForObject("SELECT email FROM users WHERE id = ?", String.class, userId);
    }

    /** Xin mã OTP bước 2 rồi trả {challengeId, code} (bỏ giới hạn 60 giây giữa hai lần gửi). */
    protected String[] otp(long vendor, String purpose) throws Exception {
        String email = emailOf(vendor);
        redis.delete("rl:otp:" + email);
        String res = mvc.perform(post("/api/v1/me/otp-challenges").header(HttpHeaders.AUTHORIZATION, vendorToken(vendor))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"purpose\":\"" + purpose + "\"}"))
                .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        return new String[] {com.jayway.jsonpath.JsonPath.read(res, "$.data.challenge_id"), mails.lastOtp(email)};
    }

    protected ResultActions withdraw(long vendor, long amount, String[] otp, String key) throws Exception {
        var req = post("/api/v1/seller/withdrawals").header(HttpHeaders.AUTHORIZATION, vendorToken(vendor))
                .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":" + amount + "}");
        if (otp != null) {
            req.header("X-OTP-Challenge-Id", otp[0]).header("X-OTP-Code", otp[1]);
        }
        if (key != null) {
            req.header("Idempotency-Key", key);
        }
        return mvc.perform(req);
    }

    /** Tạo lệnh rút thành công (OTP + khóa mới) → id lệnh. */
    protected long withdrawOk(long vendor, long amount) throws Exception {
        var r = withdraw(vendor, amount, otp(vendor, "WITHDRAWAL"), OrderTestData.key())
                .andExpect(status().isCreated()).andReturn();
        return Long.parseLong(json(r, "$.data.id"));
    }

    protected Map<String, Object> wallet(long vendor) {
        return jdbc.queryForMap("SELECT id, balance, pending_withdrawal, balance_hash FROM vendor_wallets WHERE vendor_id = ?",
                vendor);
    }

    protected Map<String, Object> withdrawal(long id) {
        return jdbc.queryForMap("SELECT * FROM withdrawal_requests WHERE id = ?", id);
    }

    protected ResultActions admin(String token, String method, String path, String body) throws Exception {
        var req = "GET".equals(method) ? get("/api/v1/admin/withdrawals" + path)
                : post("/api/v1/admin/withdrawals" + path).contentType(MediaType.APPLICATION_JSON).content(body == null ? "{}" : body);
        return mvc.perform(req.header(HttpHeaders.AUTHORIZATION, token));
    }

    /** Webhook SePay (khóa test {@code test-sepay-key}) — trả id SePay đã dùng. */
    protected long sepay(String type, long amount, String content, String referenceCode) throws Exception {
        long id = SEPAY_ID.incrementAndGet();
        String body = """
                {"id":%d,"gateway":"MBBank","transactionDate":"2026-06-08 14:25:00","accountNumber":"0001234567890",
                 "code":null,"content":"%s","transferType":"%s","transferAmount":%d,"accumulated":0,"subAccount":null,
                 "referenceCode":"%s","description":"BankAPINotify"}""".formatted(id, content, type, amount, referenceCode);
        mvc.perform(post("/api/v1/payments/sepay/webhook").contentType(MediaType.APPLICATION_JSON).content(body)
                .header(HttpHeaders.AUTHORIZATION, "Apikey test-sepay-key")).andExpect(status().isOk());
        return id;
    }

    protected long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    protected List<String> notificationEvents(long userId) {
        return jdbc.queryForList("SELECT metadata_json ->> 'event' FROM notifications WHERE channel = 'IN_APP' AND user_id = ? "
                + "ORDER BY id", String.class, userId);
    }

    protected OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }

    protected static void await(BooleanSupplier condition) throws InterruptedException {
        long until = System.currentTimeMillis() + 10_000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > until) {
                throw new AssertionError("Hết thời gian chờ điều kiện");
            }
            Thread.sleep(50);
        }
    }
}
