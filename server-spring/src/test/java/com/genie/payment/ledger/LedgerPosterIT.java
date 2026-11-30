package com.genie.payment.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.genie.payment.ledger.application.LedgerGroup;
import com.genie.payment.ledger.application.LedgerPoster;
import com.genie.payment.ledger.domain.FinancialEventType;
import com.genie.payment.ledger.domain.LedgerAccount;
import com.genie.support.IntegrationTestBase;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** UC-PAY-06 — LedgerPoster: bắt buộc trong transaction, số dư lũy kế đúng khi ghi song song (plan C3 E03.04). */
class LedgerPosterIT extends IntegrationTestBase {

    @Autowired
    LedgerPoster poster;

    @Autowired
    PlatformTransactionManager txManager;

    private static LedgerGroup group(String ref, long amount) {
        return LedgerGroup.of(ref)
                .debit(FinancialEventType.ESCROW_IN, LedgerAccount.GATEWAY_CLEARING, amount)
                .credit(FinancialEventType.ESCROW_IN, LedgerAccount.ESCROW_LIABILITY, amount)
                .build();
    }

    @Test
    void postingOutsideATransactionIsRefused() {
        assertThatThrownBy(() -> poster.post(group("ref-" + UUID.randomUUID(), 1_000)))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void runningBalancesStayConsistentUnderConcurrentPosting() throws Exception {
        TransactionTemplate tx = new TransactionTemplate(txManager);
        String prefix = "conc-" + UUID.randomUUID() + "-";
        int threads = 20;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            String ref = prefix + i;
            futures.add(pool.submit(() -> {
                start.await();
                tx.executeWithoutResult(s -> poster.post(group(ref, 10_000)));
                return null;
            }));
        }
        start.countDown();
        for (Future<?> f : futures) {
            f.get(60, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertThat(jdbc.queryForObject("SELECT count(*) FROM financial_ledger WHERE reference_id LIKE ?", Integer.class,
                prefix + "%")).isEqualTo(threads * 2);
        // chuỗi balance_after của từng tài khoản: mỗi dòng = dòng trước + Nợ − Có (không mất / không trùng lần cộng)
        for (LedgerAccount account : List.of(LedgerAccount.GATEWAY_CLEARING, LedgerAccount.ESCROW_LIABILITY)) {
            BigDecimal running = BigDecimal.ZERO;
            for (Map<String, Object> row : jdbc.queryForList(
                    "SELECT debit, credit, balance_after FROM financial_ledger WHERE account = ? ORDER BY seq",
                    account.name())) {
                running = running.add((BigDecimal) row.get("debit")).subtract((BigDecimal) row.get("credit"));
                assertThat((BigDecimal) row.get("balance_after")).isEqualByComparingTo(running);
            }
            assertThat(poster.balanceOf(account)).isEqualByComparingTo(running);
        }
    }
}
