// order cài cổng ReviewEligibility của social (plan 2026-11-28 C7 R02.02 — D2, D8; README mục 3: cạnh order → social đã có)
package com.genie.order.order.application;

import com.genie.social.review.application.ReviewEligibility;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Đọc dòng hàng bằng SQL (read-model, không nạp entity {@code Order}); {@code orders.is_reviewed} là cột thường (entity để
 * {@code @Transient}) nên bật bằng UPDATE có điều kiện — không đụng máy trạng thái đơn.
 */
@Component
public class ReviewEligibilityImpl implements ReviewEligibility {

    private final JdbcTemplate jdbc;

    public ReviewEligibilityImpl(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PurchasedLine> line(long orderItemId) {
        return jdbc.query("""
                SELECT oi.id, oi.order_id, o.customer_id, v.product_id, o.vendor_id, o.status
                FROM order_items oi
                JOIN orders o ON o.id = oi.order_id
                JOIN product_variants v ON v.id = oi.product_variant_id
                WHERE oi.id = ?""",
                (rs, n) -> new PurchasedLine(rs.getLong("id"), rs.getLong("order_id"), rs.getLong("customer_id"),
                        rs.getLong("product_id"), rs.getLong("vendor_id"), "COMPLETED".equals(rs.getString("status"))),
                orderItemId).stream().findFirst();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void markReviewed(long orderId) {
        jdbc.update("""
                UPDATE orders SET is_reviewed = TRUE
                WHERE id = ? AND is_reviewed IS NOT TRUE
                  AND NOT EXISTS (SELECT 1 FROM order_items oi
                                  WHERE oi.order_id = orders.id
                                    AND NOT EXISTS (SELECT 1 FROM product_reviews r WHERE r.order_item_id = oi.id))""",
                orderId);
    }
}
