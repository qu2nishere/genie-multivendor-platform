package com.genie.social.sentiment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

/** UC-AI-07 b4 — AI Worker gọi lại backend (API 12.1; plan 2026-11-28 C7 R06.05 — D15). */
class SentimentCallbackIT extends SentimentTestSupport {

    private final ObjectMapper om = new ObjectMapper();

    private JsonNode stored(long id) throws Exception {
        return om.readTree(jdbc.queryForObject("SELECT aspect_sentiment_json::text FROM product_reviews WHERE id = ?",
                String.class, id));
    }

    @Test
    void storesTheResultAndOverwritesOnRepeat() throws Exception {
        long id = review(completedPurchase(), 1, "Giao chậm, hộp móp");
        callback(id, TOKEN, result("NEGATIVE", 0.91)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.review_id").value(id))
                .andExpect(jsonPath("$.data.overall").value("NEGATIVE"));
        JsonNode j = stored(id);
        assertThat(j.get("overall").asText()).isEqualTo("NEGATIVE");
        assertThat(j.get("score").asDouble()).isEqualTo(0.91);
        assertThat(j.get("model").asText()).isEqualTo("phobert-genie-v1");
        assertThat(j.hasNonNull("analyzedAt")).isTrue();

        callback(id, TOKEN, result("neutral", 0.55)).andExpect(status().isOk());
        assertThat(stored(id).get("overall").asText()).isEqualTo("NEUTRAL");
        // kết quả AI không đổi hiển thị / số sao
        assertThat(jdbc.queryForObject("SELECT is_visible FROM product_reviews WHERE id = ?", Boolean.class, id)).isTrue();
    }

    @Test
    void rejectsBadTokenLabelScoreAndUnknownReview() throws Exception {
        long id = review(completedPurchase(), 4, "ổn");
        callback(id, null, result("POSITIVE", 0.9)).andExpect(status().isUnauthorized());
        callback(id, "sai-token", result("POSITIVE", 0.9)).andExpect(status().isUnauthorized());
        callback(id, TOKEN, result("HAPPY", 0.9)).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors[0].field").value("label"));
        callback(id, TOKEN, result("POSITIVE", 1.5)).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors[0].field").value("score"));
        callback(Long.MAX_VALUE, TOKEN, result("POSITIVE", 0.9)).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT aspect_sentiment_json IS NULL FROM product_reviews WHERE id = ?",
                Boolean.class, id)).isTrue();
    }
}
