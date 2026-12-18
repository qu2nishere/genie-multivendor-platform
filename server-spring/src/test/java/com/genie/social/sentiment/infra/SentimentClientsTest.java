package com.genie.social.sentiment.infra;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Giả lập PhoBERT theo từ khóa + thân request gửi AI Worker (plan 2026-11-28 C7 R06.05 — D15, N4). */
class SentimentClientsTest {

    @Test
    void stubClassifiesByKeywords() {
        assertThat(StubSentimentClient.classify("Hàng tệ, giao chậm, hộp bị vỡ").label()).isEqualTo("NEGATIVE");
        assertThat(StubSentimentClient.classify("Hàng tệ, giao chậm, hộp bị vỡ").score())
                .isEqualByComparingTo(new BigDecimal("0.97"));
        assertThat(StubSentimentClient.classify("Sản phẩm đẹp, rất hài lòng").label()).isEqualTo("POSITIVE");
        assertThat(StubSentimentClient.classify("Đã nhận hàng").label()).isEqualTo("NEUTRAL");
        assertThat(StubSentimentClient.classify("HÀNG TỆ").label()).isEqualTo("NEGATIVE");
    }

    @Test
    void requestBodyCarriesOnlyReviewIdTextAndCallback() {
        var body = HttpSentimentClient.body(5512, "Âm thanh hay", "http://backend:8080/");
        assertThat(body).containsOnlyKeys("review_id", "text", "callback_url");
        assertThat(body.get("callback_url")).isEqualTo("http://backend:8080/api/v1/internal/reviews/5512/sentiment");
    }
}
