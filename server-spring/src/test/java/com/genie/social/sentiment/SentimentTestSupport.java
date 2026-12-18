package com.genie.social.sentiment;

import static org.assertj.core.api.Assertions.assertThat;

import com.genie.social.review.ReviewTestSupport;
import java.time.OffsetDateTime;
import java.util.function.BooleanSupplier;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** Tiện ích test cảm xúc đánh giá (plan 2026-11-28 C7 R06.05). */
abstract class SentimentTestSupport extends ReviewTestSupport {

    protected static final String TOKEN = "test-internal-token";

    protected ResultActions callback(long reviewId, String token, String body) throws Exception {
        var req = MockMvcRequestBuilders.patch("/api/v1/internal/reviews/" + reviewId + "/sentiment")
                .contentType(MediaType.APPLICATION_JSON).content(body);
        if (token != null) {
            req.header("X-Internal-Token", token);
        }
        return mvc.perform(req);
    }

    protected static String result(String label, double score) {
        return "{\"label\":\"" + label + "\",\"score\":" + score + ",\"model\":\"phobert-genie-v1\"}";
    }

    /** Đánh giá có chữ tạo lúc {@code at} (đồng hồ test), cảm xúc cho trước ({@code label} null = chưa phân tích). */
    protected long analyzed(Bought b, int rating, String text, OffsetDateTime at, String label, double score)
            throws Exception {
        long id = review(b, rating, text);
        jdbc.update("UPDATE product_reviews SET created_at = ? WHERE id = ?", at, id);
        if (label != null) {
            jdbc.update("UPDATE product_reviews SET aspect_sentiment_json = jsonb_build_object('overall', ?, 'score', ?, "
                    + "'model', 'phobert-genie-v1') WHERE id = ?", label, score, id);
        }
        return id;
    }

    protected OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }

    protected static void await(BooleanSupplier condition) throws InterruptedException {
        for (int i = 0; i < 100 && !condition.getAsBoolean(); i++) {
            Thread.sleep(100);
        }
        assertThat(condition.getAsBoolean()).isTrue();
    }
}
