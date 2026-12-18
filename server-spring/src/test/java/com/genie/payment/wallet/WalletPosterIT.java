package com.genie.payment.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.genie.payment.wallet.application.WalletHasher;
import com.genie.payment.wallet.application.WalletPoster;
import com.genie.payment.wallet.application.WalletPoster.WalletIntegrityException;
import com.genie.payment.wallet.domain.WalletReferenceType;
import com.genie.payment.wallet.domain.WalletTransactionType;
import com.genie.support.IntegrationTestBase;
import com.genie.support.OrderTestData;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** ENTITY 6.4 / 6.5 — WalletPoster: khóa dòng, hash, sổ ví, cộng song song không mất (plan C3 N7, E04.05). */
class WalletPosterIT extends IntegrationTestBase {

    @Autowired
    WalletPoster poster;

    @Autowired
    WalletHasher hasher;

    @Autowired
    PlatformTransactionManager txManager;

    private Map<String, Object> wallet(long vendor) {
        return jdbc.queryForMap("SELECT id, balance, pending_withdrawal, balance_hash FROM vendor_wallets WHERE vendor_id = ?",
                vendor);
    }

    @Test
    void creditAndDebitKeepHashAndStatementConsistent() {
        long vendor = new OrderTestData(jdbc).shop();
        TransactionTemplate tx = new TransactionTemplate(txManager);
        tx.executeWithoutResult(s -> poster.credit(vendor, new BigDecimal("380000.00"),
                WalletTransactionType.CREDIT_ESCROW_RELEASE, WalletReferenceType.ORDER, "101", "giải ngân"));
        tx.executeWithoutResult(s -> poster.debit(vendor, new BigDecimal("80000.00"),
                WalletTransactionType.DEBIT_REFUND, WalletReferenceType.REFUND, "7", "thu hồi"));

        Map<String, Object> w = wallet(vendor);
        assertThat((BigDecimal) w.get("balance")).isEqualByComparingTo("300000");
        assertThat(w.get("balance_hash")).isEqualTo(hasher.hash(vendor, new BigDecimal("300000.00"), BigDecimal.ZERO));
        List<Map<String, Object>> txs = jdbc.queryForList("SELECT type, amount, balance_before, balance_after FROM "
                + "wallet_transactions WHERE wallet_id = ? ORDER BY id", w.get("id"));
        assertThat(txs).hasSize(2);
        assertThat((BigDecimal) txs.get(0).get("amount")).isEqualByComparingTo("380000");
        assertThat((BigDecimal) txs.get(0).get("balance_before")).isEqualByComparingTo("0");
        assertThat((BigDecimal) txs.get(1).get("amount")).isEqualByComparingTo("-80000");
        assertThat((BigDecimal) txs.get(1).get("balance_after")).isEqualByComparingTo("300000");

        // trừ quá khả dụng → từ chối, số dư giữ nguyên
        assertThatThrownBy(() -> tx.executeWithoutResult(s -> poster.debit(vendor, new BigDecimal("300001.00"),
                WalletTransactionType.DEBIT_ADJUSTMENT, WalletReferenceType.ADJUSTMENT, "x", null)))
                .hasMessageContaining("GNE-WAL-4001");
        assertThat((BigDecimal) wallet(vendor).get("balance")).isEqualByComparingTo("300000");
    }

    @Test
    void tamperedWalletIsRefusedAndReported() {
        long vendor = new OrderTestData(jdbc).shop();
        TransactionTemplate tx = new TransactionTemplate(txManager);
        tx.executeWithoutResult(s -> poster.ensureWallet(vendor));
        jdbc.update("UPDATE vendor_wallets SET balance = 999999 WHERE vendor_id = ?", vendor);
        int before = jdbc.queryForObject("SELECT count(*) FROM admin_notifications WHERE type = 'ESCROW_DISCREPANCY'",
                Integer.class);

        assertThatThrownBy(() -> tx.executeWithoutResult(s -> poster.credit(vendor, new BigDecimal("1000.00"),
                WalletTransactionType.CREDIT_ADJUSTMENT, WalletReferenceType.ADJUSTMENT, "x", null)))
                .isInstanceOf(WalletIntegrityException.class);
        assertThat((BigDecimal) wallet(vendor).get("balance")).isEqualByComparingTo("999999");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM admin_notifications WHERE type = 'ESCROW_DISCREPANCY'",
                Integer.class)).isEqualTo(before + 1);
    }

    @Test
    void twentyConcurrentCreditsAllLand() throws Exception {
        long vendor = new OrderTestData(jdbc).shop();
        TransactionTemplate tx = new TransactionTemplate(txManager);
        int n = 20;
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<?>> fs = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String ref = String.valueOf(i);
            fs.add(pool.submit(() -> {
                go.await();
                tx.executeWithoutResult(s -> poster.credit(vendor, new BigDecimal("1000.00"),
                        WalletTransactionType.CREDIT_ESCROW_RELEASE, WalletReferenceType.ORDER, ref, null));
                return null;
            }));
        }
        go.countDown();
        for (Future<?> f : fs) {
            f.get(60, TimeUnit.SECONDS);
        }
        pool.shutdown();
        Map<String, Object> w = wallet(vendor);
        assertThat((BigDecimal) w.get("balance")).isEqualByComparingTo("20000");
        assertThat(hasher.hash(vendor, (BigDecimal) w.get("balance"), (BigDecimal) w.get("pending_withdrawal")))
                .isEqualTo(w.get("balance_hash"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM wallet_transactions WHERE wallet_id = ?", Integer.class,
                w.get("id"))).isEqualTo(n);
    }
}
