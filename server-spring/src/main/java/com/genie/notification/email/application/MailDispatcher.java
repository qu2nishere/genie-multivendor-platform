// Gửi email vừa xếp hàng ngay sau khi transaction nghiệp vụ commit (UC-NOT-03 b2; plan 2026-12-06 C11 D4, N2)
package com.genie.notification.email.application;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

/**
 * Đưa từng id lên luồng riêng {@code mail-*} (4 luồng, hàng đợi 500 — N2): claim (thuê dòng — N9) rồi gửi. Hàng đợi đầy
 * / lỗi bất kỳ → bỏ qua, dòng vẫn {@code PENDING} chờ {@link EmailRetryJob}. Executor không đăng ký thành bean: một bean
 * {@code Executor} mới sẽ thay {@code applicationTaskExecutor} của Spring Boot cho mọi {@code @Async} khác.
 */
@Component
class MailDispatcher implements DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(MailDispatcher.class);

    private final MailOutbox outbox;
    private final MailDelivery delivery;
    private final MailBackoff backoff;
    private final Clock clock;
    private final ThreadPoolTaskExecutor executor;

    MailDispatcher(MailOutbox outbox, MailDelivery delivery, MailBackoff backoff, Clock clock,
                   @Value("${genie.mail.threads:4}") int threads,
                   @Value("${genie.mail.queue-capacity:500}") int queueCapacity) {
        this.outbox = outbox;
        this.delivery = delivery;
        this.backoff = backoff;
        this.clock = clock;
        this.executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("mail-");
        executor.setCorePoolSize(threads);
        executor.setMaxPoolSize(threads);
        executor.setQueueCapacity(queueCapacity);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(20);
        executor.initialize();
    }

    void dispatch(List<Long> ids) {
        for (Long id : ids) {
            try {
                executor.execute(() -> sendNow(id));
            } catch (RejectedExecutionException e) {
                log.warn("Hàng đợi gửi email đầy — email #{} chờ job gửi lại", id);
            }
        }
    }

    private void sendNow(long id) {
        try {
            OffsetDateTime now = OffsetDateTime.now(clock);
            outbox.claim(id, now, backoff.leaseUntil(now)).ifPresent(delivery::deliver);
        } catch (RuntimeException e) {
            log.warn("Không gửi được email #{} ngay sau commit — chờ job gửi lại: {}", id, e.toString());
        }
    }

    @Override
    public void destroy() {
        executor.shutdown();
    }
}
