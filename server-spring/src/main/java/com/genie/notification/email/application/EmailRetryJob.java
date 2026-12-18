// Gửi lại email lỗi / bị bỏ dở (API 12.2 "Gửi lại email lỗi (tối đa 3 lần) — 5 phút"; plan 2026-12-06 C11 D5)
package com.genie.notification.email.application;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Mỗi 5 phút: claim lô 50 dòng {@code EMAIL} đã đến hạn ({@code PENDING} chưa gửi được — hàng đợi đầy / tắt máy giữa
 * chừng, hoặc {@code FAILED} còn lượt) bằng {@code SKIP LOCKED}, gửi tuần tự trên luồng của job. Tối đa 10 lô một lượt.
 * Tắt cùng mọi cron bằng {@code genie.scheduling.enabled=false}.
 */
@Component
public class EmailRetryJob {

    private static final Logger log = LoggerFactory.getLogger(EmailRetryJob.class);
    private static final int MAX_BATCHES = 10;

    private final MailOutbox outbox;
    private final MailDelivery delivery;
    private final MailBackoff backoff;
    private final Clock clock;
    private final int batchSize;

    EmailRetryJob(MailOutbox outbox, MailDelivery delivery, MailBackoff backoff, Clock clock,
                  @Value("${genie.mail.retry-batch-size:50}") int batchSize) {
        this.outbox = outbox;
        this.delivery = delivery;
        this.backoff = backoff;
        this.clock = clock;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${genie.mail.retry-interval:PT5M}", initialDelayString = "PT1M")
    public void scheduled() {
        try {
            int n = runOnce();
            if (n > 0) {
                log.info("EmailRetryJob: đã xử lý {} email", n);
            }
        } catch (RuntimeException e) {
            log.error("EmailRetryJob lỗi: {}", e.toString());
        }
    }

    /** Một lượt quét; trả số email đã thử gửi. */
    public int runOnce() {
        int total = 0;
        for (int b = 0; b < MAX_BATCHES; b++) {
            OffsetDateTime now = OffsetDateTime.now(clock);
            List<MailOutbox.OutboxMail> due = outbox.claimDue(now, backoff.leaseUntil(now), batchSize);
            due.forEach(delivery::deliver);
            total += due.size();
            if (due.size() < batchSize) {
                break;
            }
        }
        return total;
    }
}
