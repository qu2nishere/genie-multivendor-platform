package com.genie.social.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.support.OrderTestData;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** UC-SOC-04 — Seller › Đánh giá + phản hồi một lần (API 10.8; plan 2026-11-28 C7 R04.03 — D11, D12). */
class SellerReviewIT extends ReviewTestSupport {

    private ResultActions list(long vendor, String filter) throws Exception {
        return mvc.perform(get("/api/v1/seller/reviews" + (filter == null ? "" : "?filter=" + filter))
                .header("Authorization", vendorAuth(vendor)));
    }

    private ResultActions reply(long vendor, long reviewId, String content) throws Exception {
        return mvc.perform(put("/api/v1/seller/reviews/" + reviewId + "/reply").header("Authorization", vendorAuth(vendor))
                .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"" + content + "\"}"));
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        for (int i = 0; i < 100 && !condition.getAsBoolean(); i++) {
            Thread.sleep(100);
        }
        assertThat(condition.getAsBoolean()).isTrue();
    }

    @Test
    void listsOwnReviewsWithFiltersSummaryAndSentiment() throws Exception {
        long vendor = shop();
        OrderTestData.Sku s = sku(vendor);
        Bought b1 = order(customer(), vendor, "COMPLETED", s);
        Bought b2 = order(customer(), vendor, "COMPLETED", s);
        Bought b3 = order(customer(), vendor, "COMPLETED", s);
        long good = review(b1, 5, "Tuyệt vời");
        long bad = review(b2, 2, "Phím bị kẹt");
        long hidden = review(b3, 1, "Spam");
        jdbc.update("UPDATE product_reviews SET is_visible = FALSE WHERE id = ?", hidden);
        jdbc.update("UPDATE product_reviews SET vendor_reply = 'Cảm ơn', vendor_replied_at = now() WHERE id = ?", good);
        jdbc.update("UPDATE product_reviews SET aspect_sentiment_json = '{\"overall\":\"NEGATIVE\",\"score\":0.91}'::jsonb "
                + "WHERE id = ?", bad);
        Bought other = completedPurchase();      // shop khác — không hiện
        review(other, 3, "khác");

        list(vendor, null).andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(3)))
                .andExpect(jsonPath("$.summary.rating_count").value(2))
                .andExpect(jsonPath("$.summary.rating_avg").value(3.5))
                .andExpect(jsonPath("$.summary.distribution.5").value(1))
                .andExpect(jsonPath("$.summary.distribution.1").value(0))
                .andExpect(jsonPath("$.summary.counts.ALL").value(3))
                .andExpect(jsonPath("$.summary.counts.UNREPLIED").value(2))
                .andExpect(jsonPath("$.summary.counts.LOW_RATING").value(2));
        list(vendor, "UNREPLIED").andExpect(jsonPath("$.data", hasSize(2)));
        list(vendor, "LOW_RATING").andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[?(@.id == " + bad + ")].sentiment.label").value("NEGATIVE"))
                .andExpect(jsonPath("$.data[?(@.id == " + hidden + ")].is_visible").value(false))
                .andExpect(jsonPath("$.data[?(@.id == " + bad + ")].product_name").isNotEmpty());
        list(vendor, "WHATEVER").andExpect(status().isUnprocessableEntity());
    }

    /** Plan 2026-12-23 rà soát F06: 5 sao nhưng AI báo tiêu cực ≥ 0,85 cũng "cần chú ý"; số đếm khớp danh sách. */
    @Test
    void needsAttentionIncludesConfidentNegativeSentiment() throws Exception {
        long vendor = shop();
        OrderTestData.Sku s = sku(vendor);
        String[] sentiments = {"{\"overall\":\"NEGATIVE\",\"score\":0.90}", "{\"overall\":\"NEGATIVE\",\"score\":0.85}",
            "{\"overall\":\"NEGATIVE\",\"score\":0.60}", "{\"overall\":\"POSITIVE\",\"score\":0.99}",
            "{\"overall\":\"NEGATIVE\"}", null};
        long[] ids = new long[sentiments.length];
        for (int i = 0; i < ids.length; i++) {
            ids[i] = review(order(customer(), vendor, "COMPLETED", s), 5, "nội dung " + i);
            jdbc.update("UPDATE product_reviews SET aspect_sentiment_json = ?::jsonb WHERE id = ?", sentiments[i], ids[i]);
        }
        long threeStars = review(order(customer(), vendor, "COMPLETED", s), 3, "tạm");

        list(vendor, "LOW_RATING").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].id", org.hamcrest.Matchers.containsInAnyOrder(
                        (int) ids[0], (int) ids[1], (int) threeStars)))
                .andExpect(jsonPath("$.pagination.total_items").value(3))
                .andExpect(jsonPath("$.summary.counts.LOW_RATING").value(3))
                .andExpect(jsonPath("$.summary.counts.ALL").value(7));
    }

    @Test
    void replyOnceNotifiesTheBuyer() throws Exception {
        Bought b = completedPurchase();
        long id = review(b, 4, "ổn");

        reply(b.vendor(), id, "Cảm ơn bạn đã ủng hộ shop, đơn TR-20260608-000141 đã ghi nhận")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").value("Cảm ơn bạn đã ủng hộ shop, đơn TR-20260608-000141 đã ghi nhận"))
                .andExpect(jsonPath("$.data.replied_at").isNotEmpty());
        reply(b.vendor(), id, "lần hai").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GNE-SOC-4094"));

        await(() -> jdbc.queryForObject("SELECT count(*) FROM notifications WHERE channel = 'IN_APP' AND user_id = ? AND type = 'REVIEW_REPLIED'",
                Integer.class, b.buyer()) == 1);
        assertThat(jdbc.queryForObject("SELECT body FROM notifications WHERE channel = 'IN_APP' AND user_id = ? AND type = 'REVIEW_REPLIED'",
                String.class, b.buyer())).startsWith("Người bán Shop ").endsWith("vừa phản hồi đánh giá của bạn");
    }

    @Test
    void rejectsPhoneNumbersOtherShopsAndEmptyText() throws Exception {
        Bought b = completedPurchase();
        long id = review(b, 2, "tệ");
        reply(b.vendor(), id, "Gọi 0912 345 678 để đổi hàng").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("GNE-SOC-4221"));
        reply(shop(), id, "Xin lỗi").andExpect(status().isNotFound());
        reply(b.vendor(), id, "<b></b>").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("GNE-VAL-4220"));
        reply(b.vendor(), id, "a".repeat(501)).andExpect(status().isUnprocessableEntity());
        assertThat(jdbc.queryForObject("SELECT vendor_reply FROM product_reviews WHERE id = ?", String.class, id)).isNull();
        // khách không vào được /seller/**
        mvc.perform(get("/api/v1/seller/reviews").header("Authorization", auth(b.buyer()))).andExpect(status().isForbidden());
    }
}
