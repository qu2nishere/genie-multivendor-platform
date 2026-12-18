package com.genie.social.sentiment;

import static org.assertj.core.api.Assertions.assertThat;

import com.genie.social.sentiment.application.SentimentRescanJob;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Quét lại 15 phút (UC-AI-07 ngoại lệ; API 12.2; plan 2026-11-28 C7 R06.05 — D16). */
class SentimentRescanJobIT extends SentimentTestSupport {

    @Autowired
    SentimentRescanJob job;

    @Test
    void resendsOnlyRecentTextReviewsWithoutResult() throws Exception {
        long due = analyzed(completedPurchase(), 2, "chưa có kết quả", now().minusHours(3), null, 0);
        long tooOld = analyzed(completedPurchase(), 2, "quá 24 giờ", now().minusHours(25), null, 0);
        long tooFresh = analyzed(completedPurchase(), 2, "vừa tạo", now().minusSeconds(30), null, 0);
        long done = analyzed(completedPurchase(), 2, "đã phân tích", now().minusHours(2), "NEGATIVE", 0.9);
        long starOnly = analyzed(completedPurchase(), 5, null, now().minusHours(2), null, 0);
        Thread.sleep(300);                         // để luồng gửi sau commit của các đánh giá vừa tạo chạy xong
        sentimentWorker.clear();

        job.run();

        List<Long> sent = sentimentWorker.requests().stream().map(r -> r.reviewId()).toList();
        assertThat(sent).contains(due).doesNotContain(tooOld, tooFresh, done, starOnly);
    }
}
