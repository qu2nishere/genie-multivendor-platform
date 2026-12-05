package com.genie.social.review;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

/** Hai request đánh giá cùng một dòng hàng cùng lúc → đúng một đánh giá, Điểm thưởng một lần (plan C7 R03.04). */
class ReviewConcurrencyIT extends ReviewTestSupport {

    @Test
    void twoParallelReviewsOfTheSameLineCreateOnlyOne() throws Exception {
        Bought b = completedPurchase();
        String[] keys = {uploadImage(b.buyer()), uploadImage(b.buyer())};
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (String key : keys) {
                results.add(pool.submit(() -> {
                    start.await();
                    return createReview(b.buyer(), "{\"order_item_id\":" + b.item() + ",\"rating\":5,\"content\":\"x\","
                            + "\"image_object_keys\":[\"" + key + "\"]}").andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
            List<Integer> codes = new ArrayList<>();
            for (Future<Integer> f : results) {
                codes.add(f.get());
            }
            assertThat(codes).containsExactlyInAnyOrder(201, 409);
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM product_reviews WHERE order_item_id = ?", Integer.class,
                b.item())).isEqualTo(1);
        assertThat(coinBalance(b.buyer())).isEqualTo(50);
        assertThat(shopRatingCount(b.vendor())).isEqualTo(1);
    }
}
