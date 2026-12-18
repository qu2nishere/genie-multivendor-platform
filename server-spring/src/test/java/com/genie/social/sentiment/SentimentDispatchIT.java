package com.genie.social.sentiment;

import static org.assertj.core.api.Assertions.assertThat;

import com.genie.social.sentiment.application.SentimentDispatcher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** UC-AI-07 b1 + ngoại lệ — gửi PhoBERT sau commit, bỏ qua đánh giá chỉ có sao, thử lại (plan C7 R06.05 — N4, N5, D16). */
class SentimentDispatchIT extends SentimentTestSupport {

    @Autowired
    SentimentDispatcher dispatcher;

    @Test
    void newReviewWithTextIsSentAfterCommitWithOnlyIdAndText() throws Exception {
        Bought b = completedPurchase();
        setName(b.buyer(), "Nguyễn Văn Bí Mật");
        long id = review(b, 2, "Pin yếu, giao chậm");
        await(() -> sentimentWorker.requests().stream().anyMatch(r -> r.reviewId() == id));
        var req = sentimentWorker.requests().stream().filter(r -> r.reviewId() == id).findFirst().orElseThrow();
        assertThat(req.text()).isEqualTo("Pin yếu, giao chậm").doesNotContain("Bí Mật");
    }

    @Test
    void starOnlyReviewIsNotSent() throws Exception {
        long id = review(completedPurchase(), 5, null);
        long marker = review(completedPurchase(), 5, "đánh dấu");      // gửi sau → chờ nó đến là đủ
        await(() -> sentimentWorker.requests().stream().anyMatch(r -> r.reviewId() == marker));
        assertThat(sentimentWorker.requests()).noneMatch(r -> r.reviewId() == id);
    }

    @Test
    void retriesThenSucceedsOrGivesUp() throws Exception {
        long id = review(completedPurchase(), 3, "bình thường");
        await(() -> sentimentWorker.requests().stream().anyMatch(r -> r.reviewId() == id));
        sentimentWorker.clear();

        sentimentWorker.failTimes(2);
        assertThat(dispatcher.dispatch(id, true)).isTrue();
        assertThat(sentimentWorker.attempts()).isEqualTo(3);         // lỗi 2 lần rồi thành công

        sentimentWorker.clear();
        sentimentWorker.failTimes(10);
        assertThat(dispatcher.dispatch(id, true)).isFalse();
        assertThat(sentimentWorker.attempts()).isEqualTo(4);         // 1 lần đầu + 3 lần thử lại
        assertThat(jdbc.queryForObject("SELECT aspect_sentiment_json IS NULL FROM product_reviews WHERE id = ?",
                Boolean.class, id)).isTrue();
    }
}
