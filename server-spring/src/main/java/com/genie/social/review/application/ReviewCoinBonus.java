// Cổng thưởng Điểm cho đánh giá có ảnh / video — module promotion cài (plan 2026-11-28 C7 N1, D7)
package com.genie.social.review.application;

/**
 * Cộng {@code amount} Điểm {@code REVIEW_BONUS} cho {@code userId} trong transaction của người gọi (Điểm là tiền — TS 4.5).
 * Idempotent theo {@code reviewId}: đã thưởng rồi → trả 0, không cộng lần hai.
 *
 * @return số Điểm thực cộng (0 khi đã thưởng trước đó)
 */
public interface ReviewCoinBonus {

    int grant(long userId, long reviewId, int amount);
}
