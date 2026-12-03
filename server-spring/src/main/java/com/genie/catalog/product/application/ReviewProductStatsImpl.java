// catalog cài cổng ReviewProductStats của social (plan 2026-11-28 C7 R02.02 — D6, N3; README mục 3: cạnh catalog → social đã có)
package com.genie.catalog.product.application;

import com.genie.social.review.application.ReviewProductStats;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * {@code products.rating} = AVG sao các đánh giá đang hiện (2 chữ số; không còn đánh giá → {@code NULL}). Khóa dòng
 * {@code products} trước rồi mới tính: transaction song song chờ khóa, câu tính chạy sau khi nó commit nên thấy đánh giá
 * của nhau (READ COMMITTED — mỗi câu một snapshot mới). Cột {@code rating} không do entity ghi ({@code @Transient}) nên
 * UPDATE thẳng không đụng {@code @Version}. Cache chi tiết sản phẩm xóa SAU commit.
 */
@Component
public class ReviewProductStatsImpl implements ReviewProductStats {

    private final JdbcTemplate jdbc;
    private final ProductDetailService details;

    public ReviewProductStatsImpl(JdbcTemplate jdbc, ProductDetailService details) {
        this.jdbc = jdbc;
        this.details = details;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void recompute(long productId) {
        jdbc.queryForList("SELECT id FROM products WHERE id = ? FOR UPDATE", Long.class, productId);
        jdbc.update("""
                UPDATE products SET rating = (
                    SELECT ROUND(AVG(r.rating)::numeric, 2) FROM product_reviews r
                    WHERE r.product_id = products.id AND r.is_visible = TRUE)
                WHERE id = ?""", productId);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    details.evict(productId);
                }
            });
        } else {
            details.evict(productId);
        }
    }
}
