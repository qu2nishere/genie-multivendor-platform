// Admin › Kiểm duyệt đánh giá (UC-SOC-05; API_SPEC 11.5; plan 2026-11-28 C7 R05.02, D14) — quyền MODERATE_REVIEW
package com.genie.social.review.api;

import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.api.PageResponse;
import com.genie.common.security.AuthUser;
import com.genie.common.security.ClientInfo;
import com.genie.common.security.CurrentUser;
import com.genie.social.review.application.ReviewModerationService;
import com.genie.social.review.application.ReviewModerationService.QueueItem;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasAuthority('MODERATE_REVIEW')")
public class AdminReviewModerationController {

    private final ReviewModerationService moderation;
    private final ApiResponseFactory responses;

    public AdminReviewModerationController(ReviewModerationService moderation, ApiResponseFactory responses) {
        this.moderation = moderation;
        this.responses = responses;
    }

    public record ModerateRequest(@NotNull Boolean isVisible, String reason, @Size(max = 2000) String note) {
    }

    @Operation(summary = "UC-SOC-05 — Hàng chờ kiểm duyệt đánh giá (gộp theo đánh giá)",
            description = "state ∈ PENDING (mặc định), HIDDEN, RESOLVED. PENDING: ≥ 3 báo cáo → AI NEGATIVE ≥ 0,85 → báo cáo "
                    + "mới nhất. summary.counts = số đánh giá mỗi tab.")
    @GetMapping("/review-reports")
    public ResponseEntity<PageResponse<QueueItem>> queue(@RequestParam(required = false) String state,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        ReviewModerationService.Page r = moderation.queue(state, page, size);
        return responses.page(r.items(), r.pagination(), r.summary());
    }

    @Operation(summary = "UC-SOC-05 — Ẩn / Giữ hiển thị / Hiện lại đánh giá",
            description = "is_visible=false → ẩn (REVIEW_HIDDEN); true với đánh giá đang ẩn → hiện lại (REVIEW_RESTORED); "
                    + "true với đánh giá đang hiện → giữ hiển thị. Đóng mọi báo cáo chờ; tính lại điểm sản phẩm / shop.")
    @PatchMapping("/reviews/{id}")
    public ResponseEntity<ApiResponse<ReviewModerationService.Moderated>> moderate(@CurrentUser AuthUser me,
            @PathVariable @Positive long id, @Valid @RequestBody ModerateRequest body, ClientInfo client) {
        return responses.ok(moderation.moderate(me.id(), id, body.isVisible(), body.reason(), body.note(), client));
    }
}
