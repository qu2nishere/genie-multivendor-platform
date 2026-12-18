package com.genie.social.review;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.support.OrderTestData;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/** UC-SOC-03 b11 — danh sách đánh giá trên trang sản phẩm (API 5.8; plan 2026-11-28 C7 R03.04 — D5, D12). */
class PublicReviewIT extends ReviewTestSupport {

    private ResultActions list(long productId, String query, String token) throws Exception {
        var req = get("/api/v1/public/products/" + productId + "/reviews" + (query == null ? "" : "?" + query));
        if (token != null) {
            req.header("Authorization", token);
        }
        return mvc.perform(req);
    }

    /** Ba người mua cùng SKU; trả [sku, b1, b2, b3]. */
    private Object[] threeBuyers() {
        long vendor = shop();
        OrderTestData.Sku s = sku(vendor);
        return new Object[] {s, order(customer(), vendor, "COMPLETED", s), order(customer(), vendor, "COMPLETED", s),
                order(customer(), vendor, "COMPLETED", s)};
    }

    @Test
    void filtersSortsMasksAndSummarizesVisibleReviewsOnly() throws Exception {
        Object[] t = threeBuyers();
        OrderTestData.Sku s = (OrderTestData.Sku) t[0];
        Bought b1 = (Bought) t[1];
        Bought b2 = (Bought) t[2];
        Bought b3 = (Bought) t[3];
        setName(b1.buyer(), "Lê Hoàng Long");
        setName(b2.buyer(), "Phạm Thu Hà");
        String img = uploadImage(b1.buyer());
        createReview(b1.buyer(), "{\"order_item_id\":" + b1.item() + ",\"rating\":5,\"content\":\"Rất tốt\","
                + "\"image_object_keys\":[\"" + img + "\"],\"is_anonymous\":true}");
        long r2 = review(b2, 3, "Tạm được");
        long r3 = review(b3, 1, "Tệ");
        jdbc.update("UPDATE product_reviews SET helpful_count = 9 WHERE id = ?", r2);
        jdbc.update("UPDATE product_reviews SET is_visible = FALSE WHERE id = ?", r3);   // đã bị ẩn

        list(s.productId(), null, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].id").value(r2))                       // nhiều Hữu ích nhất lên đầu
                .andExpect(jsonPath("$.data[0].reviewer.display_name").value("Phạm Thu Hà"))
                .andExpect(jsonPath("$.data[0].is_helpful_by_me").value(nullValue()))
                .andExpect(jsonPath("$.data[1].reviewer.display_name").value("L***g"))
                .andExpect(jsonPath("$.data[1].reviewer.avatar_url").value(nullValue()))
                .andExpect(jsonPath("$.data[1].is_anonymous").value(true))
                .andExpect(jsonPath("$.data[1].media[0].type").value("IMAGE"))
                .andExpect(jsonPath("$.data[1].media[0].url", containsString("/review-media/review/")))
                .andExpect(jsonPath("$.data[0].sentiment").doesNotExist())
                .andExpect(jsonPath("$.pagination.total_items").value(2))
                .andExpect(jsonPath("$.summary.rating_count").value(2))
                .andExpect(jsonPath("$.summary.rating_avg").value(4.0))
                .andExpect(jsonPath("$.summary.counts.ALL").value(2))
                .andExpect(jsonPath("$.summary.counts.1").value(0))
                .andExpect(jsonPath("$.summary.counts.WITH_MEDIA").value(1));

        list(s.productId(), "has_media=true", null).andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].rating").value(5));
        list(s.productId(), "rating=3", null).andExpect(jsonPath("$.data[*].id", contains((int) r2)));
        list(s.productId(), "sort=NEWEST&size=1&page=2", null).andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.pagination.total_pages").value(2));
        list(s.productId(), "rating=9", null).andExpect(status().isUnprocessableEntity());
        list(Long.MAX_VALUE, null, null).andExpect(status().isNotFound());
    }

    @Test
    void helpfulByMeNeedsAToken() throws Exception {
        Bought b = completedPurchase();
        long id = review(b, 5, "ok");
        long viewer = customer();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                "/api/v1/reviews/" + id + "/helpful-vote").header("Authorization", auth(viewer))).andExpect(status().isOk());

        list(b.product(), null, auth(viewer)).andExpect(jsonPath("$.data[0].is_helpful_by_me").value(true))
                .andExpect(jsonPath("$.data[0].helpful_count").value(1))
                .andExpect(header().string("Cache-Control", containsString("no-store")));
        list(b.product(), null, auth(customer())).andExpect(jsonPath("$.data[0].is_helpful_by_me").value(false));
    }

    @Test
    void shopReplyIsShownUnderTheReview() throws Exception {
        Bought b = completedPurchase();
        long id = review(b, 4, "ổn");
        jdbc.update("UPDATE product_reviews SET vendor_reply = 'Cảm ơn bạn', vendor_replied_at = now() WHERE id = ?", id);
        list(b.product(), null, null).andExpect(jsonPath("$.data[0].shop_reply.content").value("Cảm ơn bạn"))
                .andExpect(jsonPath("$.data[0].shop_reply.replied_at").isNotEmpty());
    }
}
