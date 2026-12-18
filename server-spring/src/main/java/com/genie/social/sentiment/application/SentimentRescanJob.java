// Quét lại đánh giá có chữ chưa có kết quả PhoBERT — 15 phút (UC-AI-07 ngoại lệ; API_SPEC 12.2; plan C7 R06.03, D16)
package com.genie.social.sentiment.application;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Lô {@code genie.sentiment.rescan-batch} đánh giá có chữ, {@code aspect_sentiment_json IS NULL}, tạo trong 24 giờ và cũ hơn
 * 2 phút (không đua với lần gửi đầu). Không khóa dòng: gửi trùng vô hại vì callback ghi đè cùng kết quả. Mỗi đánh giá thử
 * một lần — lượt sau quét tiếp. Tắt cùng mọi cron bằng {@code genie.scheduling.enabled=false}.
 */
@Component
public class SentimentRescanJob {

    private static final Logger log = LoggerFactory.getLogger(SentimentRescanJob.class);

    private final JdbcTemplate jdbc;
    private final SentimentDispatcher dispatcher;
    private final SentimentProperties props;
    private final Clock clock;

    public SentimentRescanJob(JdbcTemplate jdbc, SentimentDispatcher dispatcher, SentimentProperties props, Clock clock) {
        this.jdbc = jdbc;
        this.dispatcher = dispatcher;
        this.props = props;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "PT15M", initialDelayString = "PT3M")
    public void scheduled() {
        run();
    }

    /** @return số đánh giá AI Worker đã nhận trong lượt này */
    public int run() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<Long> ids = jdbc.queryForList("""
                SELECT id FROM product_reviews
                WHERE aspect_sentiment_json IS NULL AND comment IS NOT NULL
                  AND created_at >= ? AND created_at <= ?
                ORDER BY created_at
                LIMIT ?""", Long.class, now.minus(props.rescanWindow()), now.minus(props.rescanMinAge()),
                props.rescanBatch());
        int sent = 0;
        for (long id : ids) {
            if (dispatcher.dispatch(id, false)) {
                sent++;
            }
        }
        if (!ids.isEmpty()) {
            log.info("Quét lại cảm xúc: {} / {} đánh giá đã gửi PhoBERT", sent, ids.size());
        }
        return sent;
    }
}
