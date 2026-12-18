package com.genie.social.review.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReviewReportRepository extends JpaRepository<ReviewReport, Long> {

    /** Người này đã báo cáo đánh giá chưa (UC-SOC-05 — {@code 409 GNE-SOC-4093}). */
    boolean existsByReviewIdAndReporterId(Long reviewId, Long reporterId);

    /** Báo cáo của một đánh giá theo trạng thái — kiểm duyệt đóng các báo cáo {@code PENDING} (plan C7 D14). */
    List<ReviewReport> findByReviewIdAndStatus(Long reviewId, ReviewReportStatus status);
}
