package com.genie.social.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.support.OrderTestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** UC-SOC-05 b2–5 — hàng chờ kiểm duyệt, ẩn / giữ / hiện lại (API 11.5; plan 2026-11-28 C7 R05.03 — D14). */
class ReviewModerationIT extends ReviewTestSupport {

    private long moderator;

    @BeforeEach
    void cleanQueue() {
        jdbc.update("DELETE FROM review_reports");      // hàng chờ chỉ gồm báo cáo của test này
        moderator = staff("MODERATE_REVIEW");
    }

    private ResultActions queue(String state) throws Exception {
        return mvc.perform(get("/api/v1/admin/review-reports" + (state == null ? "" : "?state=" + state))
                .header("Authorization", staffAuth(moderator)));
    }

    private ResultActions moderate(long reviewId, String body) throws Exception {
        return mvc.perform(patch("/api/v1/admin/reviews/" + reviewId).header("Authorization", staffAuth(moderator))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void reportedBy(long reviewId, int people, String reason) {
        for (int i = 0; i < people; i++) {
            jdbc.update("INSERT INTO review_reports (review_id, reporter_id, reason, created_at, status) "
                    + "VALUES (?, ?, ?, now(), 'PENDING')", reviewId, customer(), reason);
        }
    }

    private void sentiment(long reviewId, String label, double score) {
        jdbc.update("UPDATE product_reviews SET aspect_sentiment_json = jsonb_build_object('overall', ?, 'score', ?) "
                + "WHERE id = ?", label, score, reviewId);
    }

    @Test
    void queueOrdersByReportsThenAiNegativeThenRecency() throws Exception {
        long latestOne = review(completedPurchase(), 3, "bình thường");
        long negative = review(completedPurchase(), 1, "hàng tệ quá");
        long threeReports = review(completedPurchase(), 2, "spam spam");
        long weakNegative = review(completedPurchase(), 1, "chán");
        reportedBy(threeReports, 3, "SPAM");
        reportedBy(negative, 1, "OFFENSIVE");
        reportedBy(weakNegative, 1, "OFFENSIVE");
        reportedBy(latestOne, 1, "FAKE_PURCHASE");
        jdbc.update("UPDATE review_reports SET created_at = now() - interval '1 hour' WHERE review_id <> ?", latestOne);
        sentiment(negative, "NEGATIVE", 0.9);
        sentiment(weakNegative, "NEGATIVE", 0.7);          // < 0,85 — không được ưu tiên

        queue(null).andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(4)))
                .andExpect(jsonPath("$.data[0].review_id").value(threeReports))
                .andExpect(jsonPath("$.data[0].report_count").value(3))
                .andExpect(jsonPath("$.data[0].top_reason").value("SPAM"))
                .andExpect(jsonPath("$.data[0].code").value("RV-" + threeReports))
                .andExpect(jsonPath("$.data[0].reports", hasSize(3)))
                .andExpect(jsonPath("$.data[1].review_id").value(negative))
                .andExpect(jsonPath("$.data[1].sentiment.label").value("NEGATIVE"))
                .andExpect(jsonPath("$.data[1].sentiment.score").value(0.9))
                .andExpect(jsonPath("$.data[2].review_id").value(latestOne))
                .andExpect(jsonPath("$.data[3].review_id").value(weakNegative))
                .andExpect(jsonPath("$.data[0].state").value("PENDING"))
                .andExpect(jsonPath("$.summary.counts.PENDING").value(4))
                .andExpect(jsonPath("$.summary.counts.HIDDEN").value(0));
    }

    @Test
    void hideRecomputesRatingsResolvesReportsAndAudits() throws Exception {
        long vendor = shop();
        OrderTestData.Sku s = sku(vendor);
        long good = review(order(customer(), vendor, "COMPLETED", s), 5, "tốt");
        long bad = review(order(customer(), vendor, "COMPLETED", s), 1, "đồ lừa đảo");
        reportedBy(bad, 2, "OFFENSIVE");
        assertThat(productRating(s.productId())).isEqualTo(3.0);

        moderate(bad, "{\"is_visible\":false,\"reason\":\"OFFENSIVE\",\"note\":\"ngôn từ xúc phạm\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.is_visible").value(false))
                .andExpect(jsonPath("$.data.state").value("HIDDEN"));

        assertThat(productRating(s.productId())).isEqualTo(5.0);
        assertThat(shopRatingCount(vendor)).isEqualTo(1);
        assertThat(jdbc.queryForList("SELECT DISTINCT status FROM review_reports WHERE review_id = ?", String.class, bad))
                .containsExactly("RESOLVED_HIDDEN");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM review_reports WHERE review_id = ? AND resolved_by_staff_id = ? "
                + "AND resolved_at IS NOT NULL", Integer.class, bad, moderator)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM system_logs WHERE action_type = 'REVIEW_HIDDEN' AND reference_id = ?",
                Integer.class, String.valueOf(bad))).isEqualTo(1);
        queue("HIDDEN").andExpect(jsonPath("$.data[0].review_id").value(bad))
                .andExpect(jsonPath("$.data[0].state").value("HIDDEN"));
        queue("PENDING").andExpect(jsonPath("$.data", hasSize(0)));

        // Hiện lại → điểm quay lại, ghi REVIEW_RESTORED
        moderate(bad, "{\"is_visible\":true}").andExpect(jsonPath("$.data.is_visible").value(true));
        assertThat(productRating(s.productId())).isEqualTo(3.0);
        assertThat(shopRatingCount(vendor)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM system_logs WHERE action_type = 'REVIEW_RESTORED' "
                + "AND reference_id = ?", Integer.class, String.valueOf(bad))).isEqualTo(1);
        assertThat(good).isPositive();
    }

    @Test
    void keepClosesReportsWithoutChangingRatings() throws Exception {
        Bought b = completedPurchase();
        long id = review(b, 4, "ổn");
        reportedBy(id, 1, "SPAM");
        moderate(id, "{\"is_visible\":true}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.state").value("RESOLVED"));
        assertThat(jdbc.queryForObject("SELECT status FROM review_reports WHERE review_id = ?", String.class, id))
                .isEqualTo("RESOLVED_KEPT");
        assertThat(productRating(b.product())).isEqualTo(4.0);
        queue("RESOLVED").andExpect(jsonPath("$.data[0].review_id").value(id))
                .andExpect(jsonPath("$.summary.counts.RESOLVED").value(1));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM system_logs WHERE reference_id = ?", Integer.class,
                String.valueOf(id))).isZero();
    }

    @Test
    void requiresModerateReviewPermission() throws Exception {
        long id = review(completedPurchase(), 1, "x");
        long finance = staff("VIEW_FINANCE");
        mvc.perform(get("/api/v1/admin/review-reports").header("Authorization", staffAuth(finance)))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/v1/admin/reviews/" + id).header("Authorization", staffAuth(finance))
                .contentType(MediaType.APPLICATION_JSON).content("{\"is_visible\":false}")).andExpect(status().isForbidden());
        moderate(Long.MAX_VALUE, "{\"is_visible\":false}").andExpect(status().isNotFound());
        queue("WRONG").andExpect(status().isUnprocessableEntity());
    }
}
