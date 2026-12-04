// Sàn tự xác nhận đơn chờ quá 24 giờ (UC-LOG-16 3b; plan C4 D3, H03.03; plan sửa C4 S02.01)
package com.genie.order.order.application;

import com.genie.order.order.domain.OrderRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Mỗi lượt tối đa {@value #BATCH} đơn, <b>mỗi đơn một transaction</b> ({@link OrderLifecycleService#autoConfirm} khóa đơn và
 * kiểm lại trạng thái): một đơn lỗi chỉ log WARN, không chặn đơn khác và không làm cả lô lặp lại mãi.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AutoConfirmOrdersJob {

    static final int BATCH = 100;

    private final OrderRepository orders;
    private final OrderLifecycleService lifecycle;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${genie.order.auto-confirm-interval:PT15M}")
    public void run() {
        OffsetDateTime cutoff = OffsetDateTime.now(clock).minusHours(24);
        for (Long id : orders.findIdsAwaitingConfirmation(cutoff, BATCH)) {
            try {
                lifecycle.autoConfirm(id, cutoff);
            } catch (RuntimeException e) {
                log.warn("Không tự xác nhận được đơn {}: {}", id, e.toString());
            }
        }
    }
}
