// Tương tác với một đánh giá — Hữu ích (UC-SOC-03 b11; API_SPEC 7.10; plan 2026-11-28 C7 R03.03)
package com.genie.social.review.api;

import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.security.AuthUser;
import com.genie.common.security.CurrentUser;
import com.genie.social.review.application.HelpfulVoteService;
import com.genie.social.review.application.ReviewViews.HelpfulState;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code /reviews/**} cần đăng nhập (SecurityConfig — anyRequest().authenticated()). */
@RestController
@RequestMapping("/api/v1/reviews")
public class ReviewInteractionController {

    private final HelpfulVoteService votes;
    private final ApiResponseFactory responses;

    public ReviewInteractionController(HelpfulVoteService votes, ApiResponseFactory responses) {
        this.votes = votes;
        this.responses = responses;
    }

    @Operation(summary = "UC-SOC-03 — Bấm \"Hữu ích\" (idempotent)",
            description = "Không bấm cho đánh giá của chính mình (422 GNE-VAL-4220); đánh giá ẩn / không có → 404.")
    @PutMapping("/{id}/helpful-vote")
    public ResponseEntity<ApiResponse<HelpfulState>> vote(@CurrentUser AuthUser me, @PathVariable @Positive long id) {
        return responses.ok(votes.vote(me.id(), id));
    }

    @Operation(summary = "UC-SOC-03 — Bỏ \"Hữu ích\" (idempotent)")
    @DeleteMapping("/{id}/helpful-vote")
    public ResponseEntity<ApiResponse<HelpfulState>> unvote(@CurrentUser AuthUser me, @PathVariable @Positive long id) {
        return responses.ok(votes.unvote(me.id(), id));
    }
}
