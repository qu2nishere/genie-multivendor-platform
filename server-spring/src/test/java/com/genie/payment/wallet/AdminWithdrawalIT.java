// Sàn duyệt & chuyển khoản lệnh rút — UC-ADM-05 (API_SPEC 11.6; plan C9 D9, D11, I04.04)
package com.genie.payment.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.common.mail.MailTemplate;
import com.genie.payment.wallet.application.UnconfirmedWithdrawalReminderJob;
import com.genie.payment.wallet.application.WalletHasher;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AdminWithdrawalIT extends WalletTestSupport {

    @Autowired
    WalletHasher hasher;

    @Autowired
    UnconfirmedWithdrawalReminderJob reminder;

    String code(long id) {
        return String.format("PAYOUT-%04d", id);
    }

    String transfer(long id) {
        return String.format("TRWD%04d", id);
    }

    @Test
    void onlyFinanceStaffCanSeeTheQueue() throws Exception {
        long vendor = payoutShop();
        fund(vendor, 500_000);
        long id = withdrawOk(vendor, 200_000);
        admin(staff("MANAGE_CATALOG"), "GET", "", null).andExpect(status().isForbidden());
        admin(vendorToken(vendor), "GET", "", null).andExpect(status().isForbidden());

        String finance = staff("PROCESS_PAYOUT");
        admin(finance, "GET", "?status=PENDING&size=100", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == " + id + ")].code").value(code(id)))
                .andExpect(jsonPath("$.data[?(@.id == " + id + ")].shop_kyc_status").value("VERIFIED"))
                .andExpect(jsonPath("$.data[?(@.id == " + id + ")].bank_account_masked").value("Vietcombank ••6712"))
                .andExpect(jsonPath("$.data[?(@.id == " + id + ")].is_account_verified").value(true))
                .andExpect(jsonPath("$.summary.pending_count").isNumber())
                .andExpect(jsonPath("$.summary.payable_amount").isNumber());
        admin(finance, "GET", "?status=WHATEVER", null).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void approveNeedsVerifiedShopAndReturnsTheTransferBlock() throws Exception {
        long vendor = payoutShop();
        fund(vendor, 500_000);
        long id = withdrawOk(vendor, 200_000);
        String finance = staff("PROCESS_PAYOUT");

        jdbc.update("UPDATE vendor_profiles SET kyc_status = 'SUPPLEMENT_REQUESTED' WHERE user_id = ?", vendor);
        admin(finance, "POST", "/" + id + "/approve", null)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("GNE-WAL-4092"));
        jdbc.update("UPDATE vendor_profiles SET kyc_status = 'VERIFIED' WHERE user_id = ?", vendor);

        admin(finance, "POST", "/" + id + "/approve", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"))
                .andExpect(jsonPath("$.data.transfer.account_number").value("0071000006712"))
                .andExpect(jsonPath("$.data.transfer.account_holder").value("DANG QUOC HUY"))
                .andExpect(jsonPath("$.data.transfer.amount").value(200_000))
                .andExpect(jsonPath("$.data.transfer.transfer_content").value(transfer(id)))
                .andExpect(jsonPath("$.data.transfer.qr_image_url").value(org.hamcrest.Matchers.startsWith("https://qr.sepay.vn/img")));
        Map<String, Object> row = withdrawal(id);
        assertThat(row.get("status")).isEqualTo("APPROVED");
        assertThat(row.get("approved_at")).isNotNull();
        assertThat(row.get("approved_by_admin_id")).isEqualTo(staffIdOf(finance));
        admin(finance, "GET", "/" + id + "/transfer", null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.transfer_content").value(transfer(id)));
        admin(finance, "POST", "/" + id + "/approve", null)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("GNE-WAL-4094"));
        assertThat(notificationEvents(vendor)).contains("WITHDRAWAL_APPROVED");
        String email = emailOf(vendor);
        await(() -> mails.last(email, MailTemplate.WITHDRAWAL_APPROVED).isPresent());
        assertThat(String.valueOf(mails.last(email, MailTemplate.WITHDRAWAL_APPROVED).orElseThrow().variables()
                .get("accountMasked"))).doesNotContain("0071000006712");
        admin(finance, "POST", "/999999999/approve", null).andExpect(status().isNotFound());
    }

    @Test
    void rejectReturnsTheHeldMoneyAndRecordsTheReason() throws Exception {
        long vendor = payoutShop();
        fund(vendor, 500_000);
        long id = withdrawOk(vendor, 200_000);
        String finance = staff("PROCESS_PAYOUT");

        admin(finance, "POST", "/" + id + "/reject", "{}").andExpect(status().isUnprocessableEntity());
        admin(finance, "POST", "/" + id + "/reject", "{\"reason_code\":\"OTHER\"}").andExpect(status().isUnprocessableEntity());
        admin(finance, "POST", "/" + id + "/reject", "{\"reason_code\":\"ACCOUNT_MISMATCH\",\"note\":\"Tên không khớp\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("REJECTED"));

        Map<String, Object> w = wallet(vendor);
        assertThat((BigDecimal) w.get("balance")).isEqualByComparingTo("500000");
        assertThat((BigDecimal) w.get("pending_withdrawal")).isEqualByComparingTo("0");
        assertThat(w.get("balance_hash")).isEqualTo(hasher.hash(vendor, new BigDecimal("500000.00"), new BigDecimal("0.00")));
        Map<String, Object> row = withdrawal(id);
        assertThat(row.get("rejection_code")).isEqualTo("ACCOUNT_MISMATCH");
        assertThat((String) row.get("rejection_reason")).contains("Tên không khớp");
        assertThat(count("SELECT count(*) FROM system_logs WHERE action_type = 'PAYOUT_REJECTED' AND reference_id = ?",
                String.valueOf(id))).isEqualTo(1);
        assertThat(notificationEvents(vendor)).contains("WITHDRAWAL_REJECTED");
        await(() -> mails.last(emailOf(vendor), MailTemplate.WITHDRAWAL_REJECTED).isPresent());

        admin(finance, "POST", "/" + id + "/reject", "{\"reason_code\":\"SUSPICIOUS\"}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("GNE-WAL-4094"));
        // trả tiền xong shop rút lại được
        withdrawOk(vendor, 500_000);
    }

    @Test
    void manualConfirmationDebitsTheWalletPostsTheLedgerAndAudits() throws Exception {
        long vendor = payoutShop();
        fund(vendor, 800_000);
        long id = withdrawOk(vendor, 300_000);
        String finance = staff("PROCESS_PAYOUT");

        admin(finance, "POST", "/" + id + "/complete", "{\"bank_reference\":\"FT26170123456\"}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("GNE-WAL-4094"));   // chưa duyệt
        admin(finance, "POST", "/" + id + "/approve", null).andExpect(status().isOk());
        admin(finance, "POST", "/" + id + "/complete", "{}").andExpect(status().isUnprocessableEntity());
        admin(finance, "POST", "/" + id + "/complete", "{\"bank_reference\":\"FT26170123456\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("COMPLETED"));

        Map<String, Object> w = wallet(vendor);
        assertThat((BigDecimal) w.get("balance")).isEqualByComparingTo("500000");
        assertThat((BigDecimal) w.get("pending_withdrawal")).isEqualByComparingTo("0");
        assertThat(w.get("balance_hash")).isEqualTo(hasher.hash(vendor, new BigDecimal("500000.00"), new BigDecimal("0.00")));
        Map<String, Object> row = withdrawal(id);
        assertThat(row.get("status")).isEqualTo("COMPLETED");
        assertThat(row.get("bank_reference")).isEqualTo("FT26170123456");
        Map<String, Object> debit = jdbc.queryForMap("SELECT type, amount, reference_id, reference_type FROM wallet_transactions "
                + "WHERE id = ?", row.get("wallet_transaction_id"));
        assertThat(debit.get("type")).isEqualTo("DEBIT_WITHDRAWAL");
        assertThat((BigDecimal) debit.get("amount")).isEqualByComparingTo("-300000");
        assertThat(debit.get("reference_id")).isEqualTo(code(id));
        List<Map<String, Object>> ledger = jdbc.queryForList("SELECT event_type, account, debit, credit FROM financial_ledger "
                + "WHERE reference_id = ? ORDER BY seq", code(id));
        assertThat(ledger).hasSize(2);
        assertThat(ledger).allMatch(l -> "PAYOUT_SETTLE".equals(l.get("event_type")));
        assertThat(ledger.get(0).get("account")).isEqualTo("VENDOR_PAYABLE");
        assertThat((BigDecimal) ledger.get(0).get("debit")).isEqualByComparingTo("300000");
        assertThat(ledger.get(1).get("account")).isEqualTo("BANK");
        assertThat((BigDecimal) ledger.get(1).get("credit")).isEqualByComparingTo("300000");
        assertThat(count("SELECT count(*) FROM system_logs WHERE action_type = 'PAYOUT_APPROVED' AND reference_id = ?",
                String.valueOf(id))).isEqualTo(1);
        assertThat(notificationEvents(vendor)).contains("WITHDRAWAL_COMPLETED");
        String email = emailOf(vendor);
        await(() -> mails.last(email, MailTemplate.WITHDRAWAL_COMPLETED).isPresent());
        assertThat(mails.last(email, MailTemplate.WITHDRAWAL_COMPLETED).orElseThrow().variables().get("bankReference"))
                .isEqualTo("FT26170123456");

        admin(finance, "POST", "/" + id + "/complete", "{\"bank_reference\":\"FT1\"}")
                .andExpect(status().isConflict());                                     // không chi hai lần
        assertThat((BigDecimal) wallet(vendor).get("balance")).isEqualByComparingTo("500000");
    }

    @Test
    void approvedForMoreThanADayShowsAsUnconfirmedAndStaffIsReminded() throws Exception {
        long vendor = payoutShop();
        fund(vendor, 500_000);
        long id = withdrawOk(vendor, 200_000);
        String finance = staff("PROCESS_PAYOUT");
        admin(finance, "POST", "/" + id + "/approve", null).andExpect(status().isOk());
        admin(finance, "GET", "?status=UNCONFIRMED&size=100", null)
                .andExpect(jsonPath("$.data[?(@.id == " + id + ")]").isEmpty());

        jdbc.update("UPDATE withdrawal_requests SET approved_at = ? WHERE id = ?",
                Timestamp.from(now().minusHours(25).toInstant()), id);
        admin(finance, "GET", "?status=UNCONFIRMED&size=100", null)
                .andExpect(jsonPath("$.data[?(@.id == " + id + ")].is_unconfirmed").value(true))
                .andExpect(jsonPath("$.summary.unconfirmed_count").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));
        long before = count("SELECT count(*) FROM admin_notifications WHERE type = 'WITHDRAW_REQUEST'");
        assertThat(reminder.run()).isGreaterThanOrEqualTo(1);
        assertThat(count("SELECT count(*) FROM admin_notifications WHERE type = 'WITHDRAW_REQUEST'")).isEqualTo(before + 1);
    }
}
