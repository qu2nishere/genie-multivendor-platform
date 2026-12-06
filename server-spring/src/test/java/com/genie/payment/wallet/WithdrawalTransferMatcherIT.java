// SePay báo tiền ra TRWD{id} → hoàn tất lệnh rút một lần; lệch số tiền / chưa duyệt → không tự hoàn tất (UC-ADM-05 b4; plan C9 D10)
package com.genie.payment.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;

class WithdrawalTransferMatcherIT extends WalletTestSupport {

    Map<String, Object> bank(long sepayId) {
        return jdbc.queryForMap("SELECT status, matched_type, matched_id, note FROM bank_transactions WHERE sepay_id = ?",
                sepayId);
    }

    String content(long id) {
        return String.format("TRWD%04d", id);
    }

    long approved(long vendor, long amount) throws Exception {
        long id = withdrawOk(vendor, amount);
        admin(staff("PROCESS_PAYOUT"), "POST", "/" + id + "/approve", null).andExpect(status().isOk());
        return id;
    }

    @Test
    void outgoingTransferWithTheCodeCompletesTheWithdrawalOnce() throws Exception {
        long vendor = payoutShop();
        fund(vendor, 900_000);
        long id = approved(vendor, 400_000);

        long first = sepay("out", 400_000, "GENIE CHI TIEN " + content(id), "FT26171000001");
        Map<String, Object> b = bank(first);
        assertThat(b.get("status")).isEqualTo("MATCHED");
        assertThat(b.get("matched_type")).isEqualTo("WITHDRAWAL");
        assertThat(((Number) b.get("matched_id")).longValue()).isEqualTo(id);
        Map<String, Object> row = withdrawal(id);
        assertThat(row.get("status")).isEqualTo("COMPLETED");
        assertThat(row.get("bank_reference")).isEqualTo("FT26171000001");
        assertThat(row.get("processed_by_admin_id")).isNull();
        assertThat((BigDecimal) wallet(vendor).get("balance")).isEqualByComparingTo("500000");
        assertThat(count("SELECT count(*) FROM system_logs WHERE action_type = 'PAYOUT_APPROVED' AND reference_id = ?",
                String.valueOf(id))).isEqualTo(1);

        // ngân hàng báo lại (id SePay khác, cùng nội dung) → không trừ ví lần hai
        long again = sepay("out", 400_000, content(id), "FT26171000002");
        assertThat(bank(again).get("status")).isEqualTo("UNMATCHED");
        assertThat((String) bank(again).get("note")).contains("ALREADY_COMPLETED");
        assertThat((BigDecimal) wallet(vendor).get("balance")).isEqualByComparingTo("500000");
        assertThat(count("SELECT count(*) FROM wallet_transactions WHERE type = 'DEBIT_WITHDRAWAL' AND reference_id = ?",
                String.format("PAYOUT-%04d", id))).isEqualTo(1);
    }

    @Test
    void wrongAmountOrUnapprovedWithdrawalIsLeftForStaff() throws Exception {
        long vendor = payoutShop();
        fund(vendor, 900_000);
        long id = approved(vendor, 400_000);

        long wrong = sepay("out", 399_000, content(id), "FT26171000003");
        assertThat(bank(wrong).get("status")).isEqualTo("UNMATCHED");
        assertThat((String) bank(wrong).get("note")).contains("AMOUNT_MISMATCH");
        assertThat(withdrawal(id).get("status")).isEqualTo("APPROVED");
        assertThat((BigDecimal) wallet(vendor).get("pending_withdrawal")).isEqualByComparingTo("400000");

        long other = payoutShop();
        fund(other, 500_000);
        long pending = withdrawOk(other, 200_000);
        long early = sepay("out", 200_000, content(pending), "FT26171000004");
        assertThat((String) bank(early).get("note")).contains("NOT_APPROVED");
        assertThat(withdrawal(pending).get("status")).isEqualTo("PENDING");

        // tiền VÀO mang mã TRWD không phải tiền ra của lệnh rút → không khớp lệnh rút
        long incoming = sepay("in", 400_000, content(id), "FT26171000005");
        assertThat(bank(incoming).get("matched_type")).isNull();
        assertThat(withdrawal(id).get("status")).isEqualTo("APPROVED");
    }
}
