// Nút "Hữu ích" — PUT / DELETE /reviews/{id}/helpful-vote (UC-SOC-03 b11; API_SPEC 7.10; plan 2026-11-28 C7 R03.03, D13)
package com.genie.social.review.application;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import com.genie.social.review.application.ReviewViews.HelpfulState;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Idempotent: bấm khi đã bấm / bỏ khi chưa bấm → trả trạng thái hiện tại, không đổi bộ đếm. {@code helpful_count} chỉ đổi
 * khi dòng {@code review_helpful_votes} THẬT SỰ được chèn ({@code ON CONFLICT DO NOTHING}) / xóa — bằng UPDATE nguyên tử
 * nên hai người bấm cùng lúc không mất lượt (tiền lệ {@code follower_count} UC-SOC-06).
 */
@Service
public class HelpfulVoteService {

    private final JdbcTemplate jdbc;
    private final Clock clock;

    public HelpfulVoteService(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional
    public HelpfulState vote(long userId, long reviewId) {
        guard(userId, reviewId);
        int inserted = jdbc.update("""
                INSERT INTO review_helpful_votes (review_id, user_id, created_at) VALUES (?, ?, ?)
                ON CONFLICT ON CONSTRAINT uq_review_helpful_vote DO NOTHING""",
                reviewId, userId, OffsetDateTime.now(clock));
        if (inserted == 1) {
            jdbc.update("UPDATE product_reviews SET helpful_count = helpful_count + 1 WHERE id = ?", reviewId);
        }
        return new HelpfulState(count(reviewId), true);
    }

    @Transactional
    public HelpfulState unvote(long userId, long reviewId) {
        guard(userId, reviewId);
        int deleted = jdbc.update("DELETE FROM review_helpful_votes WHERE review_id = ? AND user_id = ?", reviewId, userId);
        if (deleted == 1) {
            jdbc.update("UPDATE product_reviews SET helpful_count = GREATEST(helpful_count - 1, 0) WHERE id = ?", reviewId);
        }
        return new HelpfulState(count(reviewId), false);
    }

    /** Đánh giá phải đang hiện (ẩn / không có → 404); không bấm cho đánh giá của chính mình → 422. */
    private void guard(long userId, long reviewId) {
        Map<String, Object> r = jdbc.queryForList("SELECT customer_id, is_visible FROM product_reviews WHERE id = ?", reviewId)
                .stream().findFirst().orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (!Boolean.TRUE.equals(r.get("is_visible"))) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        if (((Number) r.get("customer_id")).longValue() == userId) {
            throw InvalidRequestException.of("review_id", "OWN_REVIEW", reviewId,
                    "Không thể bấm Hữu ích cho đánh giá của bạn.");
        }
    }

    private int count(long reviewId) {
        return jdbc.queryForObject("SELECT helpful_count FROM product_reviews WHERE id = ?", Integer.class, reviewId);
    }
}
