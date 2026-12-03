// promotion cài cổng ReviewCoinBonus của social (plan 2026-11-28 C7 R02.02 — D7; README mục 3: cạnh mới promotion → social)
package com.genie.promotion.coin.application;

import com.genie.promotion.coin.domain.CoinTransactionRepository;
import com.genie.promotion.coin.domain.CoinTransactionType;
import com.genie.social.review.application.ReviewCoinBonus;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Thưởng Điểm đánh giá có ảnh / video ({@code REVIEW_BONUS}, UC-SOC-03 b10, UC-PRO-09) — một lô hết hạn sau 12 tháng như
 * mọi lô Điểm (N7 của plan Điểm Genie). Chống cộng trùng theo {@code reference_id = review:{id}}; đánh giá bị ẩn sau đó
 * không thu hồi (D7).
 */
@Component
public class ReviewCoinBonusImpl implements ReviewCoinBonus {

    static final String LABEL = "Thưởng đánh giá có ảnh";

    private final CoinLedgerService ledger;
    private final CoinTransactionRepository transactions;
    private final Clock clock;

    public ReviewCoinBonusImpl(CoinLedgerService ledger, CoinTransactionRepository transactions, Clock clock) {
        this.ledger = ledger;
        this.transactions = transactions;
        this.clock = clock;
    }

    public static String reference(long reviewId) {
        return "review:" + reviewId;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public int grant(long userId, long reviewId, int amount) {
        if (amount <= 0 || transactions.existsByUserIdAndTypeAndReferenceId(userId, CoinTransactionType.REVIEW_BONUS,
                reference(reviewId))) {
            return 0;
        }
        ledger.credit(userId, amount, CoinTransactionType.REVIEW_BONUS, reference(reviewId), LABEL,
                OffsetDateTime.now(clock));
        return amount;
    }
}
