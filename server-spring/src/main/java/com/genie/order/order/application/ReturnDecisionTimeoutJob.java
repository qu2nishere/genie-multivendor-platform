// Hàng hoàn về shop quá hạn xử lý (48 giờ) → tự hoàn tiền cho khách (plan 2026-12-18 hoàn hàng chờ xử lý)
package com.genie.order.order.application;

import com.genie.order.order.domain.OrderRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Mỗi 15 phút (giờ VN). Lấy id theo lô ({@link OrderRepository#findIdsDueForReturnRefund}), mỗi đơn MỘT transaction
 * ({@link OrderLifecycleService#expireReturnDecision} khóa {@code SKIP LOCKED} và kiểm lại hạn) — cùng khuôn
 * {@link AutoCompleteOrdersJob}.
 */
@Component
public class ReturnDecisionTimeoutJob {

    private static final Logger log = LoggerFactory.getLogger(ReturnDecisionTimeoutJob.class);
    static final int BATCH_SIZE = 200;
    static final int MAX_PER_RUN = 2_000;

    private final OrderRepository orders;
    private final OrderLifecycleService lifecycle;
    private final TransactionTemplate tx;
    private final Clock clock;

    public ReturnDecisionTimeoutJob(OrderRepository orders, OrderLifecycleService lifecycle,
                                    PlatformTransactionManager transactionManager, Clock clock) {
        this.orders = orders;
        this.lifecycle = lifecycle;
        this.tx = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    @Scheduled(cron = "${genie.order.return-decision-cron:0 */15 * * * *}", zone = "Asia/Ho_Chi_Minh")
    public void scheduled() {
        int done = run();
        if (done > 0) {
            log.info("Đã tự hoàn tiền {} đơn hàng hoàn về shop quá {} chưa xử lý", done, lifecycle.returnDecisionWindow());
        }
    }

    /** Một lượt chạy — trả số đơn đã kết thúc. Công khai để test / công cụ dev gọi trực tiếp. */
    public int run() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        int done = 0;
        int seen = 0;
        while (seen < MAX_PER_RUN) {
            List<Long> ids = orders.findIdsDueForReturnRefund(now, BATCH_SIZE);
            if (ids.isEmpty()) {
                break;
            }
            int doneInBatch = 0;
            for (Long id : ids) {
                seen++;
                try {
                    if (Boolean.TRUE.equals(tx.execute(status -> lifecycle.expireReturnDecision(id, now)))) {
                        done++;
                        doneInBatch++;
                    }
                } catch (RuntimeException e) {
                    log.error("Tự hoàn tiền đơn hàng hoàn {} lỗi, bỏ qua lượt này: {}", id, e.toString());
                }
            }
            if (ids.size() < BATCH_SIZE || doneInBatch == 0) {
                break;
            }
        }
        return done;
    }
}
