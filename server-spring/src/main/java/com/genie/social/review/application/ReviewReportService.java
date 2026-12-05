// Báo cáo đánh giá vi phạm — POST /reviews/{id}/reports (UC-SOC-05 b1–2; API_SPEC 7.10; plan 2026-11-28 C7 R05.01, D10)
package com.genie.social.review.application;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import com.genie.social.review.domain.ProductReview;
import com.genie.social.review.domain.ProductReviewRepository;
import com.genie.social.review.domain.ReviewReport;
import com.genie.social.review.domain.ReviewReportReason;
import com.genie.social.review.domain.ReviewReportRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Người đăng nhập (khách / chủ shop) báo cáo đánh giá ĐANG HIỆN bất kỳ trừ của chính mình; nhân viên không báo cáo (họ
 * kiểm duyệt trực tiếp — 403). Báo cáo chỉ là tín hiệu ưu tiên, không tự ẩn (UC-SOC-05 ngoại lệ).
 */
@Service
public class ReviewReportService {

    public static final int MAX_NOTE = 300;

    /** {@code 201} — API 7.10. */
    public record Reported(long id, long reviewId, String reason, String status) {
    }

    private final ProductReviewRepository reviews;
    private final ReviewReportRepository reports;
    private final Clock clock;

    public ReviewReportService(ProductReviewRepository reviews, ReviewReportRepository reports, Clock clock) {
        this.reviews = reviews;
        this.reports = reports;
        this.clock = clock;
    }

    @Transactional
    public Reported report(long userId, boolean staff, long reviewId, String reason, String note) {
        if (staff) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        ReviewReportReason r = parse(reason);
        String text = ReviewText.plain(note);
        if (ReviewText.length(text) > MAX_NOTE) {
            throw InvalidRequestException.of("note", "TOO_LONG", ReviewText.length(text),
                    "Ghi chú tối đa " + MAX_NOTE + " ký tự.");
        }
        ProductReview review = reviews.findById(reviewId)
                .filter(x -> Boolean.TRUE.equals(x.getIsVisible()))
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (review.getCustomerId() == userId) {
            throw InvalidRequestException.of("review_id", "OWN_REVIEW", reviewId,
                    "Không thể báo cáo đánh giá của chính bạn.");
        }
        if (reports.existsByReviewIdAndReporterId(reviewId, userId)) {
            throw new BusinessException(ErrorCode.REVIEW_ALREADY_REPORTED);
        }
        ReviewReport saved;
        try {
            saved = reports.saveAndFlush(ReviewReport.of(reviewId, userId, r, text, OffsetDateTime.now(clock)));
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.REVIEW_ALREADY_REPORTED);   // hai lần bấm cùng lúc — UNIQUE (V33)
        }
        return new Reported(saved.getId(), reviewId, r.name(), saved.getStatus().name());
    }

    private static ReviewReportReason parse(String reason) {
        try {
            return ReviewReportReason.valueOf(reason == null ? "" : reason.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw InvalidRequestException.of("reason", "INVALID_VALUE", reason,
                    "Lý do ∈ SPAM, OFFENSIVE, FAKE_PURCHASE.");
        }
    }
}
