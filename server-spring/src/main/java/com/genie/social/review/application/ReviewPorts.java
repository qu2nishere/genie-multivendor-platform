// Bản mặc định của các cổng do social khai mà module khác cài (plan 2026-11-28 C7 R02.02) — tiền lệ OrderPorts, CheckoutPorts
package com.genie.social.review.application;

import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Module nào cài bean cùng kiểu thì bản dưới đây không được tạo. */
@Configuration(proxyBeanMethods = false)
public class ReviewPorts {

    private static final Logger log = LoggerFactory.getLogger(ReviewPorts.class);

    /** Không có module order: không có dòng hàng nào đánh giá được (mọi yêu cầu → 404). */
    @Bean
    @ConditionalOnMissingBean(ReviewEligibility.class)
    ReviewEligibility noPurchasesReviewEligibility() {
        return new ReviewEligibility() {
            @Override
            public Optional<PurchasedLine> line(long orderItemId) {
                return Optional.empty();
            }

            @Override
            public void markReviewed(long orderId) {
                // không có đơn
            }
        };
    }

    @Bean
    @ConditionalOnMissingBean(ReviewProductStats.class)
    ReviewProductStats noopReviewProductStats() {
        return productId -> log.debug("Chưa có module catalog — bỏ qua tính lại điểm sản phẩm {}", productId);
    }

    @Bean
    @ConditionalOnMissingBean(ReviewShopStats.class)
    ReviewShopStats noopReviewShopStats() {
        return vendorUserId -> log.debug("Chưa có module vendor — bỏ qua tính lại điểm shop {}", vendorUserId);
    }

    @Bean
    @ConditionalOnMissingBean(ReviewCoinBonus.class)
    ReviewCoinBonus noReviewCoinBonus() {
        return (userId, reviewId, amount) -> 0;
    }
}
