// TS 14 — rút tiền song song không vượt số dư (plan C9 I03.04, rủi ro "Rút song song vượt số dư")
package com.genie.payment.wallet;

import static org.assertj.core.api.Assertions.assertThat;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.payment.wallet.application.WalletHasher;
import com.genie.payment.wallet.application.WithdrawalService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class WithdrawalConcurrencyIT extends WalletTestSupport {

    @Autowired
    WithdrawalService withdrawals;

    @Autowired
    WalletHasher hasher;

    @Test
    void tenParallelRequestsHoldAtMostTheAvailableBalanceAndOpenOneWithdrawal() throws Exception {
        long vendor = payoutShop();
        fund(vendor, 1_000_000);
        int n = 10;
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<String>> results = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            results.add(pool.submit(() -> {
                go.await();
                try {
                    withdrawals.request(vendor, 300_000, com.genie.common.security.ClientInfo.system());
                    return "OK";
                } catch (BusinessException e) {
                    return e.getErrorCode().name();
                }
            }));
        }
        go.countDown();
        List<String> outcomes = new ArrayList<>();
        for (Future<String> f : results) {
            outcomes.add(f.get(60, TimeUnit.SECONDS));
        }
        pool.shutdown();

        assertThat(outcomes).filteredOn("OK"::equals).hasSize(1);
        assertThat(outcomes).filteredOn(o -> !"OK".equals(o)).allMatch(ErrorCode.WITHDRAWAL_ALREADY_OPEN.name()::equals);
        Map<String, Object> w = wallet(vendor);
        assertThat((BigDecimal) w.get("pending_withdrawal")).isEqualByComparingTo("300000");
        assertThat((BigDecimal) w.get("balance")).isEqualByComparingTo("1000000");
        assertThat(hasher.hash(vendor, (BigDecimal) w.get("balance"), (BigDecimal) w.get("pending_withdrawal")))
                .isEqualTo(w.get("balance_hash"));
        assertThat(count("SELECT count(*) FROM withdrawal_requests WHERE wallet_id = ?", w.get("id"))).isEqualTo(1);
    }
}
