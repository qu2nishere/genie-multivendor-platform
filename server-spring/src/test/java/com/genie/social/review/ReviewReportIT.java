package com.genie.social.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** UC-SOC-05 b1–2 — báo cáo đánh giá (API 7.10; plan 2026-11-28 C7 R05.03 — D10). */
class ReviewReportIT extends ReviewTestSupport {

    private ResultActions report(String token, long reviewId, String reason, String note) throws Exception {
        return mvc.perform(post("/api/v1/reviews/" + reviewId + "/reports").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"" + reason + "\",\"note\":" + (note == null ? "null" : "\"" + note + "\"") + "}"));
    }

    @Test
    void customerAndShopOwnerCanReportOnceEach() throws Exception {
        Bought b = completedPurchase();
        long id = review(b, 1, "Shop lừa đảo");
        long reporter = customer();

        report(auth(reporter), id, "SPAM", "<i>quảng cáo</i>").andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.review_id").value(id))
                .andExpect(jsonPath("$.data.reason").value("SPAM"))
                .andExpect(jsonPath("$.data.status").value("PENDING"));
        report(auth(reporter), id, "OFFENSIVE", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GNE-SOC-4093"));
        // chủ shop bị đánh giá báo cáo đánh giá của shop mình
        report(vendorAuth(b.vendor()), id, "FAKE_PURCHASE", "đối thủ đặt hàng").andExpect(status().isCreated());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM review_reports WHERE review_id = ?", Integer.class, id))
                .isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT note FROM review_reports WHERE review_id = ? AND reporter_id = ?",
                String.class, id, reporter)).isEqualTo("quảng cáo");
        // báo cáo không tự ẩn đánh giá
        assertThat(jdbc.queryForObject("SELECT is_visible FROM product_reviews WHERE id = ?", Boolean.class, id)).isTrue();
    }

    @Test
    void rejectsOwnHiddenUnknownStaffAndBadInput() throws Exception {
        Bought b = completedPurchase();
        long id = review(b, 1, "tệ");
        report(auth(b.buyer()), id, "SPAM", null).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors[0].field").value("review_id"));
        report(auth(customer()), id, "OTHER", null).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors[0].field").value("reason"));
        report(auth(customer()), id, "SPAM", "x".repeat(301)).andExpect(status().isUnprocessableEntity());
        report(staffAuth(staff("MODERATE_REVIEW")), id, "SPAM", null).andExpect(status().isForbidden());
        report(auth(customer()), Long.MAX_VALUE, "SPAM", null).andExpect(status().isNotFound());
        jdbc.update("UPDATE product_reviews SET is_visible = FALSE WHERE id = ?", id);
        report(auth(customer()), id, "SPAM", null).andExpect(status().isNotFound());
    }
}
