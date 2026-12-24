package com.genie.order.order.application;

import com.genie.admin.users.application.UserOrderStats;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/** Cột "Số đơn" ở {@code /admin/users}: đơn khách đã đặt, không tính đơn đã hủy — một câu cho cả trang (plan 2026-12-23 N05.01). */
@Component
class UserOrderStatsImpl implements UserOrderStats {

    private final NamedParameterJdbcTemplate jdbc;

    UserOrderStatsImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Map<Long, Integer> orderCounts(Collection<Long> userIds) {
        Map<Long, Integer> out = new HashMap<>();
        if (!userIds.isEmpty()) {
            jdbc.query("""
                    SELECT customer_id, count(*) FROM orders
                    WHERE customer_id IN (:ids) AND status <> 'CANCELLED' GROUP BY customer_id""",
                    new MapSqlParameterSource("ids", userIds), rs -> {
                        out.put(rs.getLong(1), rs.getInt(2));
                    });
        }
        return out;
    }
}
