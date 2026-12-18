// Gửi đánh giá mới cho PhoBERT sau commit, có thử lại (UC-AI-07 b1 + ngoại lệ; plan 2026-11-28 C7 R06.01, N5, D15, D16)
package com.genie.social.sentiment.application;

import com.genie.social.review.event.ReviewCreatedEvent;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * {@code @Async} + {@code AFTER_COMMIT}: lỗi AI Worker không ảnh hưởng việc lưu đánh giá (N5). Đánh giá chỉ có số sao → không
 * gọi. Gửi lỗi → chờ {@code genie.sentiment.retry-delays} (2 / 8 / 30 giây) rồi thử lại, không giữ transaction nào; vẫn lỗi
 * → để {@code NULL}, {@link SentimentRescanJob} quét lại.
 */
@Component
public class SentimentDispatcher {

    private static final Logger log = LoggerFactory.getLogger(SentimentDispatcher.class);

    private final SentimentClient client;
    private final JdbcTemplate jdbc;
    private final SentimentProperties props;

    public SentimentDispatcher(SentimentClient client, JdbcTemplate jdbc, SentimentProperties props) {
        this.client = client;
        this.jdbc = jdbc;
        this.props = props;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCreated(ReviewCreatedEvent e) {
        if (e.hasText()) {
            dispatch(e.reviewId(), true);
        }
    }

    /**
     * Gửi một đánh giá; {@code retry = false} chỉ thử một lần (job quét lại tự lặp ở lượt sau).
     *
     * @return {@code true} khi AI Worker đã nhận
     */
    public boolean dispatch(long reviewId, boolean retry) {
        String text = jdbc.queryForList("SELECT comment FROM product_reviews WHERE id = ?", String.class, reviewId)
                .stream().findFirst().orElse(null);
        if (text == null || text.isBlank()) {
            return false;
        }
        List<Duration> delays = retry ? props.retryDelays() : List.of();
        for (int attempt = 0; ; attempt++) {
            try {
                client.analyze(reviewId, text);
                return true;
            } catch (RuntimeException ex) {
                if (attempt >= delays.size()) {
                    log.warn("Không gửi được đánh giá {} cho PhoBERT sau {} lần: {}", reviewId, attempt + 1, ex.getMessage());
                    return false;
                }
                log.info("Gửi đánh giá {} cho PhoBERT lỗi (lần {}), thử lại sau {}: {}", reviewId, attempt + 1,
                        delays.get(attempt), ex.getMessage());
                if (!sleep(delays.get(attempt))) {
                    return false;
                }
            }
        }
    }

    /** Tách riêng để test thay bằng không chờ. */
    protected boolean sleep(Duration d) {
        try {
            Thread.sleep(d.toMillis());
            return true;
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
