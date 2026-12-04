// UC-ORD-12 — tự hoàn tất đơn sau 7 ngày kể từ khi giao, giải ngân ngay trong lượt (API 12.2; plan 2026-11-30 C5 Q13)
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
 * Mỗi giờ phút 0 (giờ VN). Lấy id theo lô (SQL ở {@link OrderRepository#findIdsDueForAutoComplete}), mỗi đơn MỘT transaction
 * ({@link OrderLifecycleService#autoComplete} khóa {@code SKIP LOCKED} và kiểm lại điều kiện) — lỗi một đơn không làm hỏng cả
 * lô (LLD 10; tiền lệ {@code ExpiredSessionSweeper}).
 */
@Component
public class AutoCompleteOrdersJob {

    private static final Logger log = LoggerFactory.getLogger(AutoCompleteOrdersJob.class);
    static final int BATCH_SIZE = 200;
    static final int MAX_PER_RUN = 2_000;

    private final OrderRepository orders;
    private final OrderLifecycleService lifecycle;
    private final TransactionTemplate tx;
    private final Clock clock;

    public AutoCompleteOrdersJob(OrderRepository orders, OrderLifecycleService lifecycle,
                                 PlatformTransactionManager transactionManager, Clock clock) {
        this.orders = orders;
        this.lifecycle = lifecycle;
        this.tx = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    @Scheduled(cron = "${genie.order.auto-complete-cron:0 0 * * * *}", zone = "Asia/Ho_Chi_Minh")
    public void scheduled() {
        int done = run();
        if (done > 0) {
            log.info("Đã tự hoàn tất {} đơn quá {} kể từ khi giao", done, lifecycle.autoCompleteAfter());
        }
    }

    /** Một lượt chạy — trả số đơn đã hoàn tất. Công khai để test / công cụ dev gọi trực tiếp. */
    public int run() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        OffsetDateTime cutoff = now.minus(lifecycle.autoCompleteAfter());
        int done = 0;
        int seen = 0;
        while (seen < MAX_PER_RUN) {
            List<Long> ids = orders.findIdsDueForAutoComplete(cutoff, BATCH_SIZE);
            if (ids.isEmpty()) {
                break;
            }
            int doneInBatch = 0;
            for (Long id : ids) {
                seen++;
                try {
                    if (Boolean.TRUE.equals(tx.execute(status -> lifecycle.autoComplete(id, now)))) {
                        done++;
                        doneInBatch++;
                    }
                } catch (RuntimeException e) {
                    log.error("Tự hoàn tất đơn {} lỗi, bỏ qua lượt này: {}", id, e.toString());
                }
            }
            if (ids.size() < BATCH_SIZE || doneInBatch == 0) {
                break;   // hết đơn tới hạn, hoặc cả lô đang bị giữ / lỗi — để lượt sau
            }
        }
        return done;
    }
}
