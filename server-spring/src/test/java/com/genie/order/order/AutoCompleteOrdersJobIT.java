package com.genie.order.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.order.order.application.AutoCompleteOrdersJob;
import com.genie.order.order.event.OrderPaidEvent;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** UC-ORD-12 — tự hoàn tất sau 7 ngày + hoàn tất ngay sau đối soát COD (plan 2026-11-30 C5 Q13, Q14). */
class AutoCompleteOrdersJobIT extends BuyerOrderTestSupport {

    @Autowired
    AutoCompleteOrdersJob job;
    @Autowired
    ApplicationEventPublisher events;
    @Autowired
    PlatformTransactionManager txManager;

    @Test
    void dueOrdersAreCompletedAndPaidOutOthersAreLeft() throws Exception {
        One due = paidVnpay(300_000);
        delivered(due.orderId(), now().minusDays(8));
        One early = paidVnpay(310_000);
        delivered(early.orderId(), now().minusDays(6));
        One returning = paidVnpay(320_000);
        delivered(returning.orderId(), now().minusDays(9));
        refundRequest(returning.orderId(), returning.buyer(), "REQUESTED");
        One codUnremitted = cod(330_000);
        delivered(codUnremitted.orderId(), now().minusDays(9));
        One codRemitted = cod(340_000);
        delivered(codRemitted.orderId(), now().minusDays(9));
        codRemitted(codRemitted.orderId());
        BigDecimal start = wallet(due.vendor());

        assertThat(job.run()).isGreaterThanOrEqualTo(2);

        assertThat(orderStatus(due.orderId())).isEqualTo("COMPLETED");
        assertThat(escrowStatus(due.orderId())).isEqualTo("RELEASED");
        assertThat(wallet(due.vendor())).isGreaterThan(start);
        assertThat(orderStatus(early.orderId())).isEqualTo("DELIVERED");
        assertThat(orderStatus(returning.orderId())).isEqualTo("DELIVERED");
        assertThat(orderStatus(codUnremitted.orderId())).isEqualTo("DELIVERED");
        assertThat(escrowStatus(codUnremitted.orderId())).isEqualTo("PENDING_FUNDING");
        assertThat(orderStatus(codRemitted.orderId())).isEqualTo("COMPLETED");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM system_logs WHERE action_type = 'ORDER_STATUS_CHANGED' AND "
                + "reference_id = ? AND details::text LIKE '%AUTO_COMPLETE_7D%'", Integer.class,
                String.valueOf(due.orderId()))).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notifications WHERE channel = 'IN_APP' AND user_id = ? AND title LIKE '%đã hoàn tất'",
                Integer.class, due.buyer())).isEqualTo(1);

        // lượt sau không làm lại
        BigDecimal after = wallet(due.vendor());
        job.run();
        assertThat(wallet(due.vendor())).isEqualByComparingTo(after);
    }

    @Test
    void confirmReceiptAndJobRacingReleaseOnce() throws Exception {
        One o = paidVnpay(250_000);
        delivered(o.orderId(), now().minusDays(8));
        BigDecimal net = jdbc.queryForObject("SELECT net_amount FROM escrow_ledgers WHERE order_id = ?", BigDecimal.class,
                o.orderId());
        BigDecimal start = wallet(o.vendor());

        ExecutorService pool = Executors.newFixedThreadPool(4);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            futures.add(pool.submit(() -> {
                go.await();
                return job.run();
            }));
            futures.add(pool.submit(() -> {
                go.await();
                return confirmReceipt(o.buyer(), o.orderId()).andReturn().getResponse().getStatus();
            }));
        }
        go.countDown();
        for (Future<?> f : futures) {
            f.get(30, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertThat(orderStatus(o.orderId())).isEqualTo("COMPLETED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("RELEASED");
        assertThat(wallet(o.vendor())).isEqualByComparingTo(start.add(net));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM wallet_transactions w JOIN vendor_wallets v ON v.id = w.wallet_id "
                + "WHERE v.vendor_id = ? AND w.type = 'CREDIT_ESCROW_RELEASE'", Integer.class, o.vendor())).isEqualTo(1);
        confirmReceipt(o.buyer(), o.orderId()).andExpect(status().isOk());
    }

    @Test
    void codRemittanceCompletesAtOnceWhenBuyerAlreadyConfirmed() throws Exception {
        One confirmed = cod(150_000);
        delivered(confirmed.orderId(), now().minusDays(2));
        confirmReceipt(confirmed.buyer(), confirmed.orderId()).andExpect(status().isOk());
        One waiting = cod(160_000);
        delivered(waiting.orderId(), now().minusDays(3));

        remit(confirmed);
        remit(waiting);

        assertThat(orderStatus(confirmed.orderId())).isEqualTo("COMPLETED");
        assertThat(escrowStatus(confirmed.orderId())).isEqualTo("RELEASED");
        assertThat(orderStatus(waiting.orderId())).isEqualTo("PAID");   // chưa xác nhận, mới giao 3 ngày → chờ cron
        assertThat(escrowStatus(waiting.orderId())).isEqualTo("HELD");
    }

    /** Thay bước đối soát của C4: ký quỹ HELD + đơn PAID rồi phát OrderPaidEvent (COD) trong cùng transaction. */
    private void remit(One o) {
        new TransactionTemplate(txManager).executeWithoutResult(s -> {
            codRemitted(o.orderId());
            events.publishEvent(new OrderPaidEvent(o.orderId(), "TR-" + o.orderId(), o.sessionId(), o.buyer(), o.vendor(),
                    "COD", now()));
        });
    }
}
