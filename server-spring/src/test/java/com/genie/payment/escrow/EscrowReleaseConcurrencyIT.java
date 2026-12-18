package com.genie.payment.escrow;

import static org.assertj.core.api.Assertions.assertThat;

import com.genie.payment.PaymentTestSupport;
import com.genie.payment.escrow.application.EscrowFacade;
import com.genie.payment.escrow.application.EscrowReleaseJob;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** TS 14 / plan C3 N10 — cron + "Đã nhận hàng" + một instance cron khác cùng lúc trên một ký quỹ → ví cộng đúng một lần. */
class EscrowReleaseConcurrencyIT extends PaymentTestSupport {

    @Autowired
    EscrowReleaseJob job;
    @Autowired
    EscrowFacade facade;
    @Autowired
    PlatformTransactionManager txManager;

    @Test
    void parallelReleasesCreditTheWalletExactlyOnce() throws Exception {
        for (int round = 0; round < 3; round++) {
            Placed p = placeOneShop("VNPAY", 200_000 + round * 1000L);
            ipn(vnpayCallback(latestCode(p.sessionId()), p.amount(), true));
            long orderId = jdbc.queryForObject("SELECT id FROM orders WHERE checkout_session_id = ?", Long.class,
                    p.sessionId());
            long vendor = p.a().vendorUserId();
            jdbc.update("UPDATE orders SET status = 'COMPLETED' WHERE id = ?", orderId);
            jdbc.update("UPDATE escrow_ledgers SET release_eligible_at = ? WHERE order_id = ?",
                    OffsetDateTime.now(clock).minusMinutes(1), orderId);
            BigDecimal net = jdbc.queryForObject("SELECT net_amount FROM escrow_ledgers WHERE order_id = ?",
                    BigDecimal.class, orderId);

            ExecutorService pool = Executors.newFixedThreadPool(4);
            CountDownLatch go = new CountDownLatch(1);
            TransactionTemplate tx = new TransactionTemplate(txManager);
            List<Callable<Object>> work = List.of(
                    () -> { go.await(); return job.run(); },
                    () -> { go.await(); return job.run(); },
                    () -> { go.await(); return tx.execute(s -> facade.releaseNow(orderId, OffsetDateTime.now(clock))); },
                    () -> { go.await(); return tx.execute(s -> facade.releaseNow(orderId, OffsetDateTime.now(clock))); });
            List<Future<Object>> futures = new ArrayList<>();
            for (Callable<Object> c : work) {
                futures.add(pool.submit(c));
            }
            go.countDown();
            for (Future<Object> f : futures) {
                f.get();
            }
            pool.shutdown();

            assertThat(jdbc.queryForObject("SELECT status FROM escrow_ledgers WHERE order_id = ?", String.class, orderId))
                    .isEqualTo("RELEASED");
            assertThat(jdbc.queryForObject("SELECT balance FROM vendor_wallets WHERE vendor_id = ?", BigDecimal.class,
                    vendor)).isEqualByComparingTo(net);
            assertThat(jdbc.queryForObject("SELECT count(*) FROM wallet_transactions t JOIN vendor_wallets w ON "
                    + "w.id = t.wallet_id WHERE w.vendor_id = ?", Integer.class, vendor)).isEqualTo(1);
            assertThat(jdbc.queryForObject("SELECT count(*) FROM financial_ledger WHERE order_id = ? AND event_type = "
                    + "'PAYOUT_ACCRUE'", Integer.class, orderId)).isEqualTo(1);
            assertThat(jdbc.queryForObject("SELECT count(*) FROM system_logs WHERE action_type = 'ESCROW_RELEASED' AND "
                    + "reference_id = ?", Integer.class, String.valueOf(orderId))).isEqualTo(1);
        }
    }
}
