package com.genie.social.review.application;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Cửa công khai của kiểm duyệt đánh giá: mỗi khách có bao nhiêu đánh giá đang bị nhân viên ẩn (hiện lại thì thôi tính). */
@Component
public class HiddenReviewFacade {

    private final NamedParameterJdbcTemplate jdbc;

    public HiddenReviewFacade(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** {@code userId → số đánh giá bị ẩn}; người không có thì vắng mặt trong map. */
    @Transactional(readOnly = true)
    public Map<Long, Integer> hiddenCounts(Collection<Long> customerIds) {
        Map<Long, Integer> out = new HashMap<>();
        if (!customerIds.isEmpty()) {
            jdbc.query("""
                    SELECT customer_id, count(*) FROM product_reviews
                    WHERE customer_id IN (:ids) AND is_visible = FALSE GROUP BY customer_id""",
                    new MapSqlParameterSource("ids", customerIds), rs -> {
                        out.put(rs.getLong(1), rs.getInt(2));
                    });
        }
        return out;
    }
}
