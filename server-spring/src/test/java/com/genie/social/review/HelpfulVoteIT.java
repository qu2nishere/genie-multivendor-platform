package com.genie.social.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/** UC-SOC-03 b11 — "Hữu ích" idempotent (API 7.10; plan 2026-11-28 C7 R03.04 — D13). */
class HelpfulVoteIT extends ReviewTestSupport {

    private ResultActions vote(long user, long reviewId) throws Exception {
        return mvc.perform(put("/api/v1/reviews/" + reviewId + "/helpful-vote").header("Authorization", auth(user)));
    }

    private ResultActions unvote(long user, long reviewId) throws Exception {
        return mvc.perform(delete("/api/v1/reviews/" + reviewId + "/helpful-vote").header("Authorization", auth(user)));
    }

    private int count(long reviewId) {
        return jdbc.queryForObject("SELECT helpful_count FROM product_reviews WHERE id = ?", Integer.class, reviewId);
    }

    @Test
    void voteTwiceCountsOnceAndUnvoteIsIdempotent() throws Exception {
        Bought b = completedPurchase();
        long id = review(b, 5, "ok");
        long a = customer();
        long c = customer();

        vote(a, id).andExpect(status().isOk()).andExpect(jsonPath("$.data.helpful_count").value(1))
                .andExpect(jsonPath("$.data.is_helpful_by_me").value(true));
        vote(a, id).andExpect(jsonPath("$.data.helpful_count").value(1));
        vote(c, id).andExpect(jsonPath("$.data.helpful_count").value(2));
        unvote(a, id).andExpect(jsonPath("$.data.helpful_count").value(1))
                .andExpect(jsonPath("$.data.is_helpful_by_me").value(false));
        unvote(a, id).andExpect(status().isOk()).andExpect(jsonPath("$.data.helpful_count").value(1));
        assertThat(count(id)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM review_helpful_votes WHERE review_id = ?", Integer.class, id))
                .isEqualTo(1);
    }

    @Test
    void cannotVoteOwnOrHiddenReviews() throws Exception {
        Bought b = completedPurchase();
        long id = review(b, 5, "ok");
        vote(b.buyer(), id).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("GNE-VAL-4220"))
                .andExpect(jsonPath("$.errors[0].field").value("review_id"));
        jdbc.update("UPDATE product_reviews SET is_visible = FALSE WHERE id = ?", id);
        vote(customer(), id).andExpect(status().isNotFound());
        vote(customer(), Long.MAX_VALUE).andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/reviews/" + id + "/helpful-vote")).andExpect(status().isUnauthorized());
    }
}
