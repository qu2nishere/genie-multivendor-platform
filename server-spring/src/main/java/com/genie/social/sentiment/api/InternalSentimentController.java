// Callback của AI Worker — PATCH /api/v1/internal/reviews/{id}/sentiment (UC-AI-07 b4; API_SPEC 12.1; plan C7 R06.02)
package com.genie.social.sentiment.api;

import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.social.sentiment.application.SentimentResultService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Chỉ qua {@code InternalTokenFilter} (header {@code X-Internal-Token}; thiếu / sai → 401) — tiền lệ InternalKycController. */
@RestController
@RequestMapping("/api/v1/internal/reviews")
public class InternalSentimentController {

    private final SentimentResultService results;
    private final ApiResponseFactory responses;

    public InternalSentimentController(SentimentResultService results, ApiResponseFactory responses) {
        this.results = results;
        this.responses = responses;
    }

    public record ResultRequest(@NotNull String label, @NotNull BigDecimal score, @NotNull String model) {
    }

    @Operation(summary = "UC-AI-07 — Nhận kết quả phân tích cảm xúc PhoBERT từ AI Worker",
            description = "label ∈ POSITIVE, NEUTRAL, NEGATIVE; score 0–1; gọi lại trùng ghi đè (idempotent).")
    @PatchMapping("/{id}/sentiment")
    public ResponseEntity<ApiResponse<SentimentResultService.Applied>> result(@PathVariable long id,
                                                                              @Valid @RequestBody ResultRequest body) {
        return responses.ok(results.apply(id, body.label(), body.score(), body.model()));
    }
}
