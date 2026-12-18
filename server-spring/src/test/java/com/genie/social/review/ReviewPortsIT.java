package com.genie.social.review;

import static org.assertj.core.api.Assertions.assertThat;

import com.genie.social.review.application.ReviewCoinBonus;
import com.genie.social.review.application.ReviewEligibility;
import com.genie.social.review.application.ReviewProductStats;
import com.genie.social.review.application.ReviewShopStats;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Bốn bản cài cổng của social ở order / catalog / vendor / promotion (plan 2026-11-28 C7 R02.04 — D2, D6, D7, D8). */
class ReviewPortsIT extends ReviewTestSupport {

    @Autowired
    ReviewEligibility eligibility;

    @Autowired
    ReviewProductStats productStats;

    @Autowired
    ReviewShopStats shopStats;

    @Autowired
    ReviewCoinBonus coinBonus;

    @Autowired
    PlatformTransactionManager txManager;

    private void inTx(Runnable r) {
        new TransactionTemplate(txManager).executeWithoutResult(s -> r.run());
    }

    /** Chèn thẳng một đánh giá (không qua API) để kiểm phần tính điểm. */
    private long insertReview(Bought b, long itemId, long productId, int rating, boolean visible) {
        return jdbc.queryForObject("""
                INSERT INTO product_reviews (order_item_id, product_id, customer_id, vendor_id, rating, is_visible, created_at,
                                             helpful_count, is_anonymous)
                VALUES (?, ?, ?, ?, ?, ?, now(), 0, FALSE) RETURNING id""", Long.class,
                itemId, productId, b.buyer(), b.vendor(), rating, visible);
    }

    @Test
    void eligibilityReadsTheLineAndMarksTheOrderOnlyWhenEveryLineIsReviewed() {
        long vendor = shop();
        Bought b = order(customer(), vendor, "COMPLETED", sku(vendor), sku(vendor));

        var line = eligibility.line(b.item()).orElseThrow();
        assertThat(line.orderId()).isEqualTo(b.orderId());
        assertThat(line.customerId()).isEqualTo(b.buyer());
        assertThat(line.productId()).isEqualTo(b.product());
        assertThat(line.vendorUserId()).isEqualTo(vendor);
        assertThat(line.orderCompleted()).isTrue();
        assertThat(eligibility.line(Long.MAX_VALUE)).isEmpty();

        insertReview(b, b.itemIds().get(0), b.productIds().get(0), 5, true);
        inTx(() -> eligibility.markReviewed(b.orderId()));
        assertThat(orderReviewed(b.orderId())).isFalse();   // còn một dòng chưa đánh giá

        insertReview(b, b.itemIds().get(1), b.productIds().get(1), 4, true);
        inTx(() -> eligibility.markReviewed(b.orderId()));
        assertThat(orderReviewed(b.orderId())).isTrue();
    }

    @Test
    void deliveredOrderIsNotCompleted() {
        long vendor = shop();
        Bought b = order(customer(), vendor, "DELIVERED", sku(vendor));
        assertThat(eligibility.line(b.item()).orElseThrow().orderCompleted()).isFalse();
    }

    @Test
    void productAndShopRatingsCountOnlyVisibleReviews() {
        long vendor = shop();
        var a = sku(vendor);
        var c = sku(vendor);
        Bought b1 = order(customer(), vendor, "COMPLETED", a, c);
        Bought b2 = order(customer(), vendor, "COMPLETED", a);
        insertReview(b1, b1.itemIds().get(0), a.productId(), 5, true);
        insertReview(b2, b2.item(), a.productId(), 2, false);          // bị ẩn — không tính
        insertReview(b1, b1.itemIds().get(1), c.productId(), 4, true);

        inTx(() -> {
            productStats.recompute(a.productId());
            productStats.recompute(c.productId());
            shopStats.recompute(vendor);
        });

        assertThat(productRating(a.productId())).isEqualTo(5.0);
        assertThat(productRating(c.productId())).isEqualTo(4.0);
        assertThat(shopRating(vendor)).isEqualByComparingTo(new BigDecimal("4.50"));
        assertThat(shopRatingCount(vendor)).isEqualTo(2);

        jdbc.update("UPDATE product_reviews SET is_visible = FALSE WHERE product_id = ?", c.productId());
        inTx(() -> {
            productStats.recompute(c.productId());
            shopStats.recompute(vendor);
        });
        assertThat(productRating(c.productId())).isNull();                 // không còn đánh giá hiện
        assertThat(shopRating(vendor)).isEqualByComparingTo(new BigDecimal("5.00"));
        assertThat(shopRatingCount(vendor)).isEqualTo(1);
    }

    @Test
    void coinBonusIsGrantedOncePerReview() {
        Bought b = completedPurchase();
        long reviewId = insertReview(b, b.item(), b.product(), 5, true);

        int[] first = new int[1];
        int[] second = new int[1];
        inTx(() -> first[0] = coinBonus.grant(b.buyer(), reviewId, 50));
        inTx(() -> second[0] = coinBonus.grant(b.buyer(), reviewId, 50));

        assertThat(first[0]).isEqualTo(50);
        assertThat(second[0]).isZero();
        assertThat(coinBalance(b.buyer())).isEqualTo(50);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM coin_transactions WHERE user_id = ? AND type = 'REVIEW_BONUS' "
                + "AND reference_id = ?", Integer.class, b.buyer(), "review:" + reviewId)).isEqualTo(1);
    }
}
