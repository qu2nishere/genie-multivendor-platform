// Seller › Phân tích › Cảm xúc đánh giá — GET /seller/analytics/sentiment (UC-AI-07 b5; API_SPEC 10.9; plan C7 R06.04, D17)
package com.genie.social.sentiment.api;

import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.security.AuthUser;
import com.genie.common.security.CurrentUser;
import com.genie.social.sentiment.application.SellerSentimentStats;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/seller/analytics")
public class SellerSentimentController {

    private final SellerSentimentStats stats;
    private final ApiResponseFactory responses;

    public SellerSentimentController(SellerSentimentStats stats, ApiResponseFactory responses) {
        this.stats = stats;
        this.responses = responses;
    }

    @Operation(summary = "UC-AI-07 — Cảm xúc đánh giá của shop (PhoBERT)",
            description = "range ∈ today, 7d (mặc định), 30d, 90d, custom (from, to YYYY-MM-DD). Chỉ đánh giá đang hiện, có "
                    + "chữ, score ≥ 0,6; weekly theo tuần (thứ Hai, giờ VN); top_negative_products ≤ 5.")
    @GetMapping("/sentiment")
    public ResponseEntity<ApiResponse<SellerSentimentStats.Stats>> sentiment(@CurrentUser AuthUser me,
            @RequestParam(required = false) String range, @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        return responses.ok(stats.stats(me.id(), range, from, to));
    }
}
