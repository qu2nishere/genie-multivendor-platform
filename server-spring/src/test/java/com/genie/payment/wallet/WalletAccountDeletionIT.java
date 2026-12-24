// Shop còn tiền trên sàn thì chưa xóa được tài khoản — UC-AUTH-10, API_SPEC 3.5
package com.genie.payment.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.payment.wallet.application.WalletAccountDeletionBlocker;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class WalletAccountDeletionIT extends WalletTestSupport {

    @Autowired
    WalletAccountDeletionBlocker blocker;

    ResultActions askCode(long vendor) throws Exception {
        return mvc.perform(post("/api/v1/me/otp-challenges").header(HttpHeaders.AUTHORIZATION, vendorToken(vendor))
                .contentType(MediaType.APPLICATION_JSON).content("{\"purpose\":\"ACCOUNT_DELETION\"}"));
    }

    @Test
    void walletBalanceBlocksBeforeCodeIsSent() throws Exception {
        long vendor = payoutShop();
        fund(vendor, 250_000);

        askCode(vendor).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GNE-USR-4091"))
                .andExpect(jsonPath("$.details.wallet_balance").value(250_000))
                .andExpect(jsonPath("$.details.escrow_held").doesNotExist());
    }

    @Test
    void emptyWalletDoesNotBlock() throws Exception {
        long vendor = payoutShop();

        assertThat(blocker.blockingDetails(vendor)).isEmpty();
        askCode(vendor).andExpect(status().is2xxSuccessful());
    }

    /** Đơn đã kết thúc nhưng tiền còn ở ký quỹ (vd hàng thất lạc, chờ giải ngân sớm) vẫn là tiền của shop. */
    @Test
    void heldEscrowBlocksToo() throws Exception {
        long vendor = payoutShop();
        long u = buyer();
        long addr = data.address(u, 79, "26740", true);
        long line = addLine(u, data.sku(vendor, 200_000, 5).variantId(), 1);
        var r = place(u, addr, "VNPAY", line).andExpect(status().isCreated()).andReturn();
        long session = Long.parseLong(json(r, "$.data.id"));
        ipn(vnpayCallback(latestCode(session), Long.parseLong(json(r, "$.data.summary.grand_total")), true));
        long net = jdbc.queryForObject("SELECT net_amount FROM escrow_ledgers WHERE vendor_id = ?", Long.class, vendor);

        assertThat(blocker.blockingDetails(vendor)).containsEntry("escrow_held", net).doesNotContainKey("wallet_balance");
    }
}
