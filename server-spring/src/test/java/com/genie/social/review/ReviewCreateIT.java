package com.genie.social.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** UC-SOC-03 — khách đánh giá dòng hàng đã mua (plan 2026-11-28 C7 R03.04 — D1, D2, D4, D6, D7, D8). */
class ReviewCreateIT extends ReviewTestSupport {

    private static String body(long item, int rating, String content, String images, String video, boolean anon) {
        return "{\"order_item_id\":" + item + ",\"rating\":" + rating + ",\"content\":"
                + (content == null ? "null" : "\"" + content + "\"") + ",\"image_object_keys\":" + images
                + ",\"video_object_key\":" + (video == null ? "null" : "\"" + video + "\"") + ",\"is_anonymous\":" + anon + "}";
    }

    @Test
    void completedLineWithoutMediaUpdatesRatingsAndMarksOrderReviewed() throws Exception {
        Bought b = completedPurchase();

        createReview(b.buyer(), body(b.item(), 4, "<b>Hàng</b> tốt, giao nhanh", "[]", null, false))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.coins_awarded").value(0));

        assertThat(productRating(b.product())).isEqualTo(4.0);
        assertThat(shopRating(b.vendor())).isEqualByComparingTo(new BigDecimal("4.00"));
        assertThat(shopRatingCount(b.vendor())).isEqualTo(1);
        assertThat(orderReviewed(b.orderId())).isTrue();
        assertThat(coinBalance(b.buyer())).isZero();
        var row = jdbc.queryForMap("SELECT comment, customer_id, vendor_id, product_id, image_urls_json FROM product_reviews "
                + "WHERE order_item_id = ?", b.item());
        assertThat(row.get("comment")).isEqualTo("Hàng tốt, giao nhanh");     // bỏ thẻ HTML
        assertThat(((Number) row.get("vendor_id")).longValue()).isEqualTo(b.vendor());
        assertThat(row.get("image_urls_json")).isNull();
    }

    @Test
    void photoReviewMovesFilesAndAwardsFiftyPoints() throws Exception {
        Bought b = completedPurchase();
        String a = uploadImage(b.buyer());
        String c = uploadImage(b.buyer());

        var r = createReview(b.buyer(), body(b.item(), 5, "Đẹp", "[\"" + a + "\",\"" + c + "\"]", null, true))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.coins_awarded").value(50)).andReturn();
        long id = Long.parseLong(json(r, "$.data.id"));

        assertThat(coinBalance(b.buyer())).isEqualTo(50);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM coin_transactions WHERE user_id = ? AND type = 'REVIEW_BONUS'",
                Integer.class, b.buyer())).isEqualTo(1);
        String images = jdbc.queryForObject("SELECT image_urls_json::text FROM product_reviews WHERE id = ?", String.class, id);
        assertThat(images).contains("review/" + id + "/").doesNotContain("tmp/");
        String movedKey = images.substring(images.indexOf("review/"), images.indexOf('"', images.indexOf("review/")));
        assertThat(existsInSilo(movedKey)).isTrue();
        assertThat(existsInSilo(a)).isFalse();
        assertThat(jdbc.queryForObject("SELECT is_anonymous FROM product_reviews WHERE id = ?", Boolean.class, id)).isTrue();
    }

    @Test
    void videoOnlyAlsoEarnsTheBonus() throws Exception {
        Bought b = completedPurchase();
        String v = upload(b.buyer(), "REVIEW_VIDEO", "video/mp4", new byte[] {0, 0, 0, 24, 'f', 't', 'y', 'p'});
        createReview(b.buyer(), body(b.item(), 5, null, "[]", v, false))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.coins_awarded").value(50));
        assertThat(jdbc.queryForObject("SELECT video_url FROM product_reviews WHERE order_item_id = ?", String.class, b.item()))
                .startsWith("review/");
    }

    @Test
    void rejectsLinesThatAreNotCompletedOrNotMineOrAlreadyReviewed() throws Exception {
        long vendor = shop();
        Bought delivered = order(customer(), vendor, "DELIVERED", sku(vendor));
        createReview(delivered.buyer(), reviewBody(delivered.item(), 5, "ok"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("GNE-SOC-4092"));

        Bought done = completedPurchase();
        long stranger = customer();
        createReview(stranger, reviewBody(done.item(), 5, "ok"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("GNE-ORD-4041"));
        createReview(done.buyer(), reviewBody(Long.MAX_VALUE, 5, "ok"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("GNE-ORD-4041"));

        createReview(done.buyer(), reviewBody(done.item(), 5, "ok")).andExpect(status().isCreated());
        createReview(done.buyer(), reviewBody(done.item(), 1, "lần hai"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("GNE-SOC-4091"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM product_reviews WHERE order_item_id = ?", Integer.class,
                done.item())).isEqualTo(1);
    }

    @Test
    void orderIsMarkedReviewedOnlyWhenEveryLineHasAReview() throws Exception {
        long vendor = shop();
        Bought b = order(customer(), vendor, "COMPLETED", sku(vendor), sku(vendor));
        createReview(b.buyer(), reviewBody(b.itemIds().get(0), 5, "một")).andExpect(status().isCreated());
        assertThat(orderReviewed(b.orderId())).isFalse();
        createReview(b.buyer(), reviewBody(b.itemIds().get(1), 3, "hai")).andExpect(status().isCreated());
        assertThat(orderReviewed(b.orderId())).isTrue();
        assertThat(shopRating(b.vendor())).isEqualByComparingTo(new BigDecimal("4.00"));
        assertThat(shopRatingCount(b.vendor())).isEqualTo(2);
    }

    @Test
    void validatesInput() throws Exception {
        Bought b = completedPurchase();
        createReview(b.buyer(), reviewBody(b.item(), 6, "x")).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("GNE-VAL-4220"));
        createReview(b.buyer(), reviewBody(b.item(), 5, "a".repeat(1001))).andExpect(status().isUnprocessableEntity());
        String six = "[" + "\"tmp/user/1/x.png\",".repeat(5) + "\"tmp/user/1/y.png\"]";
        createReview(b.buyer(), body(b.item(), 5, "x", six, null, false)).andExpect(status().isUnprocessableEntity());
        // khóa tệp của người khác → 422, không lưu gì
        long other = customer();
        String foreign = uploadImage(other);
        createReview(b.buyer(), body(b.item(), 5, "x", "[\"" + foreign + "\"]", null, false))
                .andExpect(status().isUnprocessableEntity());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM product_reviews WHERE order_item_id = ?", Integer.class,
                b.item())).isZero();
        assertThat(orderReviewed(b.orderId())).isFalse();
    }

    @Test
    void requiresLogin() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/me/reviews")
                .contentType("application/json").content(reviewBody(1, 5, "x"))).andExpect(status().isUnauthorized());
    }
}
