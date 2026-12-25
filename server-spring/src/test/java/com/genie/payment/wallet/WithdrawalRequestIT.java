// Shop gửi yêu cầu rút tiền — UC-ADM-04 (API_SPEC 10.10, 3.5; plan C9 D2–D5, D12, I03.04)
package com.genie.payment.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.payment.wallet.application.WalletHasher;
import com.genie.support.OrderTestData;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class WithdrawalRequestIT extends WalletTestSupport {

    @Autowired
    WalletHasher hasher;

    @Test
    void verifiedShopHoldsAvailableBalanceForANewWithdrawal() throws Exception {
        long vendor = payoutShop();
        fund(vendor, 1_000_000);
        long admins = count("SELECT count(*) FROM admin_notifications WHERE type = 'WITHDRAW_REQUEST'");

        String key = OrderTestData.key();
        var r = withdraw(vendor, 400_000, otp(vendor, "WITHDRAWAL"), key)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.amount").value(400_000))
                .andExpect(jsonPath("$.data.bank_account_masked").value("Vietcombank ••6712"))
                .andExpect(jsonPath("$.data.code").value(org.hamcrest.Matchers.matchesPattern("PAYOUT-\\d{4,}")))
                .andReturn();
        long id = Long.parseLong(json(r, "$.data.id"));

        // D2: balance giữ nguyên, pending tăng → khả dụng giảm; hash niêm phong lại; chưa có dòng sổ ví mới
        Map<String, Object> w = wallet(vendor);
        assertThat((BigDecimal) w.get("balance")).isEqualByComparingTo("1000000");
        assertThat((BigDecimal) w.get("pending_withdrawal")).isEqualByComparingTo("400000");
        assertThat(w.get("balance_hash")).isEqualTo(hasher.hash(vendor, new BigDecimal("1000000.00"),
                new BigDecimal("400000.00")));
        assertThat(count("SELECT count(*) FROM wallet_transactions WHERE wallet_id = ?", w.get("id"))).isEqualTo(1);

        // N2: chụp tài khoản nhận tại lúc tạo lệnh
        Map<String, Object> row = withdrawal(id);
        assertThat(row.get("status")).isEqualTo("PENDING");
        assertThat(row.get("bank_account_number")).isEqualTo("0071000006712");
        assertThat(row.get("bank_account_name")).isEqualTo("DANG QUOC HUY");
        assertThat(row.get("wallet_id")).isEqualTo(w.get("id"));

        // thông báo shop + nhân viên tài chính
        assertThat(notificationEvents(vendor)).contains("WITHDRAWAL_REQUESTED");
        assertThat(count("SELECT count(*) FROM admin_notifications WHERE type = 'WITHDRAW_REQUEST'")).isEqualTo(admins + 1);

        // nhật ký: đúng một dòng, số tài khoản đã che (plan 2026-12-23 rà soát F04)
        String logged = jdbc.queryForObject("SELECT details FROM system_logs WHERE action_type = 'WITHDRAWAL_REQUESTED' "
                + "AND reference_id = ?", String.class, String.valueOf(id));
        assertThat(logged).contains("400000").doesNotContain("0071000006712");

        // gửi lại cùng Idempotency-Key → trả đúng lệnh cũ, không tạo lệnh mới
        withdraw(vendor, 400_000, otp(vendor, "WITHDRAWAL"), key)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(id));
        assertThat(count("SELECT count(*) FROM withdrawal_requests WHERE wallet_id = ?", w.get("id"))).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM system_logs WHERE action_type = 'WITHDRAWAL_REQUESTED' AND reference_id = ?",
                String.valueOf(id))).isEqualTo(1);
    }

    @Test
    void rejectsMissingOtpBelowMinimumOverBalanceAndSecondOpenRequest() throws Exception {
        long vendor = payoutShop();
        fund(vendor, 500_000);

        withdraw(vendor, 200_000, null, OrderTestData.key())
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("GNE-AUTH-4222"));
        withdraw(vendor, 99_000, otp(vendor, "WITHDRAWAL"), OrderTestData.key())
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("GNE-WAL-4221"));
        withdraw(vendor, 500_001, otp(vendor, "WITHDRAWAL"), OrderTestData.key())
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("GNE-WAL-4001"))
                .andExpect(jsonPath("$.details.available_balance").value(500_000));
        withdraw(vendor, 200_000, otp(vendor, "WITHDRAWAL"), null)
                .andExpect(status().isUnprocessableEntity());                         // thiếu Idempotency-Key

        withdrawOk(vendor, 200_000);
        withdraw(vendor, 100_000, otp(vendor, "WITHDRAWAL"), OrderTestData.key())
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("GNE-WAL-4093"));
        assertThat((BigDecimal) wallet(vendor).get("pending_withdrawal")).isEqualByComparingTo("200000");
        assertThat(count("SELECT count(*) FROM system_logs WHERE action_type = 'WITHDRAWAL_REQUESTED' AND user_id = ?",
                vendor)).isEqualTo(1);
    }

    @Test
    void otpIsRefusedUntilThePayoutAccountIsVerified() throws Exception {
        long vendor = data.shop();          // VERIFIED nhưng chưa có tài khoản nhận tiền
        fund(vendor, 500_000);
        redis.delete("rl:otp:" + emailOf(vendor));
        mvc.perform(post("/api/v1/me/otp-challenges").header(HttpHeaders.AUTHORIZATION, vendorToken(vendor))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"purpose\":\"WITHDRAWAL\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("GNE-WAL-4032"))
                .andExpect(jsonPath("$.details.next").value("/seller/settings"));

        // tài khoản bị bỏ xác minh sau khi đã có mã → service vẫn chặn
        long other = payoutShop();
        fund(other, 500_000);
        String[] code = otp(other, "WITHDRAWAL");
        jdbc.update("UPDATE vendor_profiles SET payout_account_verified_at = NULL WHERE user_id = ?", other);
        withdraw(other, 200_000, code, OrderTestData.key())
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("GNE-WAL-4032"));
    }

    @Test
    void payoutAccountCannotBeRemovedWhileAWithdrawalIsOpen() throws Exception {
        long vendor = payoutShop();
        fund(vendor, 500_000);
        withdrawOk(vendor, 300_000);
        redis.delete("rl:otp:" + emailOf(vendor));
        mvc.perform(post("/api/v1/me/otp-challenges").header(HttpHeaders.AUTHORIZATION, vendorToken(vendor))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"purpose\":\"PAYOUT_ACCOUNT_DELETE\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GNE-WAL-4091"));
    }

    @Test
    void tamperedWalletBlocksWithdrawal() throws Exception {
        long vendor = payoutShop();
        fund(vendor, 500_000);
        String[] code = otp(vendor, "WITHDRAWAL");
        jdbc.update("UPDATE vendor_wallets SET balance = 9000000 WHERE vendor_id = ?", vendor);
        withdraw(vendor, 200_000, code, OrderTestData.key())
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("GNE-WAL-4095"));
        assertThat(count("SELECT count(*) FROM withdrawal_requests r JOIN vendor_wallets w ON w.id = r.wallet_id "
                + "WHERE w.vendor_id = ?", vendor)).isZero();
    }
}
