// Nhắc shop trễ bàn giao và tự hủy sau 7 ngày trễ (policy 10.7; UC-LOG-01; plan 2026-12-24 SL07.02–03)
package com.genie.order.order.application;

import com.genie.order.order.domain.OrderRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Mỗi giờ. Lấy id theo lô, <b>mỗi đơn một transaction</b> ({@link OrderLifecycleService#checkHandover} khóa
 * {@code SKIP LOCKED} rồi kiểm lại mọi điều kiện): một đơn lỗi chỉ ghi log, không chặn đơn khác. Tắt bằng
 * {@code genie.order.handover-enabled=false} khi đơn vị vận chuyển gặp sự cố diện rộng.
 */
@Component
public class OverdueHandoverJob {

    private static final Logger log = LoggerFactory.getLogger(OverdueHandoverJob.class);
    static final int BATCH_SIZE = 200;
    static final int MAX_PER_RUN = 2_000;

    private final OrderRepository orders;
    private final OrderLifecycleService lifecycle;
    private final HandoverPolicy policy;
    private final Clock clock;
    private final boolean enabled;

    public OverdueHandoverJob(OrderRepository orders, OrderLifecycleService lifecycle, HandoverPolicy policy, Clock clock,
                              @Value("${genie.order.handover-enabled:true}") boolean enabled) {
        this.orders = orders;
        this.lifecycle = lifecycle;
        this.policy = policy;
        this.clock = clock;
        this.enabled = enabled;
    }

    /** Số đơn đã nhắc / cảnh báo / hủy trong một lượt. */
    public record Result(int reminded, int warned, int cancelled) {
    }

    @Scheduled(cron = "${genie.order.handover-cron:0 20 * * * *}", zone = "Asia/Ho_Chi_Minh")
    public void scheduled() {
        if (!enabled) {
            return;
        }
        Result r = run();
        if (r.reminded() + r.warned() + r.cancelled() > 0) {
            log.info("Đơn trễ bàn giao: nhắc {}, cảnh báo {}, tự hủy {}", r.reminded(), r.warned(), r.cancelled());
        }
    }

    /** Một lượt chạy. Công khai để test / công cụ dev gọi trực tiếp. */
    public Result run() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        int[] done = new int[HandoverStep.values().length];
        long after = 0;
        for (int seen = 0; seen < MAX_PER_RUN; ) {
            List<Long> ids = orders.findIdsOverdueHandover(now, policy.window().toSeconds(),
                    now.minus(policy.cancelAfter()).plus(policy.finalNotice()), now.minus(policy.cancelAfter()),
                    now.minus(policy.finalNotice()), after, BATCH_SIZE);
            for (Long id : ids) {
                seen++;
                after = id;
                try {
                    done[lifecycle.checkHandover(id, now).ordinal()]++;
                } catch (RuntimeException e) {
                    log.warn("Không xử lý được đơn trễ bàn giao {}: {}", id, e.toString());
                }
            }
            if (ids.size() < BATCH_SIZE) {
                break;
            }
        }
        return new Result(done[HandoverStep.REMINDED.ordinal()], done[HandoverStep.WARNED.ordinal()],
                done[HandoverStep.CANCELLED.ordinal()]);
    }

    /** Việc đã làm với một đơn. */
    public enum HandoverStep { NONE, REMINDED, WARNED, CANCELLED }
}
