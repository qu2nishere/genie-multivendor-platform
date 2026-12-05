// Seller › Đánh giá — GET /seller/reviews, PUT /seller/reviews/{id}/reply (UC-SOC-04; API_SPEC 10.8; plan 2026-11-28 C7 R04.01)
package com.genie.social.review.api;

import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.api.PageResponse;
import com.genie.common.security.AuthUser;
import com.genie.common.security.CurrentUser;
import com.genie.social.review.application.SellerReviewService;
import com.genie.social.review.application.ReviewViews.SellerReview;
import com.genie.social.review.application.ReviewViews.ShopReply;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** {@code /seller/**} đã yêu cầu VENDOR + shop VERIFIED (SecurityConfig, cổng KYC). */
@RestController
@RequestMapping("/api/v1/seller/reviews")
public class SellerReviewController {

    private final SellerReviewService service;
    private final ApiResponseFactory responses;

    public SellerReviewController(SellerReviewService service, ApiResponseFactory responses) {
        this.service = service;
        this.responses = responses;
    }

    public record ReplyRequest(@NotBlank @Size(max = 2000) String content) {
    }

    @Operation(summary = "UC-SOC-04 — Đánh giá của shop (Tất cả / Chưa phản hồi / Cần chú ý ≤ 3★)",
            description = "Gồm cả đánh giá đã bị ẩn; sentiment (PhoBERT, UC-AI-07) chỉ shop thấy.")
    @GetMapping
    public ResponseEntity<PageResponse<SellerReview>> list(@CurrentUser AuthUser me,
            @RequestParam(required = false) String filter, @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        SellerReviewService.Page r = service.list(me.id(), filter, page, size);
        return responses.page(r.items(), r.pagination(), r.summary());
    }

    @Operation(summary = "UC-SOC-04 — Shop phản hồi đánh giá (một lần, ≤ 500 ký tự, không chứa SĐT)",
            description = "422 GNE-SOC-4221 có số điện thoại; 409 GNE-SOC-4094 đã phản hồi; 404 đánh giá không thuộc shop.")
    @PutMapping("/{id}/reply")
    public ResponseEntity<ApiResponse<ShopReply>> reply(@CurrentUser AuthUser me, @PathVariable @Positive long id,
                                                        @Valid @RequestBody ReplyRequest body) {
        return responses.ok(service.reply(me.id(), id, body.content()));
    }
}
