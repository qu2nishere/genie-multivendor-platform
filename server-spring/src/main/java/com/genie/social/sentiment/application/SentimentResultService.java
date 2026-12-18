// Lưu kết quả PhoBERT — callback PATCH /internal/reviews/{id}/sentiment (UC-AI-07 b4; API_SPEC 12.1; plan C7 R06.02, D15)
package com.genie.social.sentiment.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.genie.common.cache.JsonCache;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import com.genie.social.review.domain.ProductReview;
import com.genie.social.review.domain.ProductReviewRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * {@code aspect_sentiment_json = {"overall", "score", "model", "analyzedAt"}} qua {@link ProductReview#attachSentiment};
 * gọi lại trùng ghi đè (idempotent). Chỉ tham khảo: không đổi {@code is_visible}, số sao hay điểm shop (N4). Sau commit
 * xóa cache thống kê của shop ({@code sentiment:vendor:{id}:…}). Đường stub đi chung service này (D15).
 */
@Service
public class SentimentResultService {

    public static final Set<String> LABELS = Set.of("POSITIVE", "NEUTRAL", "NEGATIVE");

    public record Applied(long reviewId, String overall) {
    }

    private final ProductReviewRepository reviews;
    private final ObjectMapper json;
    private final JsonCache cache;
    private final Clock clock;

    public SentimentResultService(ProductReviewRepository reviews, ObjectMapper json, JsonCache cache, Clock clock) {
        this.reviews = reviews;
        this.json = json;
        this.cache = cache;
        this.clock = clock;
    }

    public static String cachePrefix(long vendorUserId) {
        return "sentiment:vendor:" + vendorUserId + ":";
    }

    @Transactional
    public Applied apply(long reviewId, String label, BigDecimal score, String model) {
        String l = label == null ? "" : label.trim().toUpperCase();
        if (!LABELS.contains(l)) {
            throw InvalidRequestException.of("label", "INVALID_VALUE", label, "label ∈ POSITIVE, NEUTRAL, NEGATIVE.");
        }
        if (score == null || score.signum() < 0 || score.compareTo(BigDecimal.ONE) > 0) {
            throw InvalidRequestException.of("score", "OUT_OF_RANGE", score, "score trong khoảng 0–1.");
        }
        if (model == null || model.isBlank() || model.length() > 100) {
            throw InvalidRequestException.of("model", "INVALID_VALUE", model, "model 1–100 ký tự.");
        }
        ProductReview review = reviews.findById(reviewId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        ObjectNode node = json.createObjectNode();
        node.put("overall", l);
        node.put("score", score.setScale(4, RoundingMode.HALF_UP));
        node.put("model", model.trim());
        node.put("analyzedAt", OffsetDateTime.now(clock).toString());
        review.attachSentiment(node.toString());
        long vendor = review.getVendorId();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    cache.evictPrefix(cachePrefix(vendor));
                }
            });
        }
        return new Applied(reviewId, l);
    }
}
