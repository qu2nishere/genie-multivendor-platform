package com.genie.support.dispute.application;

import com.genie.admin.users.application.UserWarningStats;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Cột "Cảnh báo" ở {@code /admin/users}, phần của shop: số khiếu nại nhân viên phân xử người mua đúng
 * ({@code REFUND_NOW} / {@code RETURN_THEN_REFUND}). Shop tự đồng ý, shop thắng ({@code DENY}) và lỗi hãng không tính (plan
 * 2026-12-23 N05.02, QN7).
 */
@Component
class ShopFaultStats implements UserWarningStats {

    private final NamedParameterJdbcTemplate jdbc;

    ShopFaultStats(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Map<Long, Integer> warningCounts(Collection<Long> userIds) {
        Map<Long, Integer> out = new HashMap<>();
        if (!userIds.isEmpty()) {
            jdbc.query("""
                    SELECT o.vendor_id, count(*) FROM refund_requests r JOIN orders o ON o.id = r.order_id
                    WHERE o.vendor_id IN (:ids) AND r.dispute_outcome IN ('REFUND_NOW', 'RETURN_THEN_REFUND')
                    GROUP BY o.vendor_id""", new MapSqlParameterSource("ids", userIds), rs -> {
                out.put(rs.getLong(1), rs.getInt(2));
            });
        }
        return out;
    }
}
