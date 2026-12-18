// Đánh giá trên trang sản phẩm — GET /public/products/{id}/reviews (UC-SOC-03 b11; API_SPEC 5.8; plan 2026-11-28 C7 R03.02)
package com.genie.social.review.api;

import com.genie.common.api.ApiResponseFactory;
import com.genie.common.api.PageResponse;
import com.genie.common.security.AuthUser;
import com.genie.common.security.CurrentUser;
import com.genie.social.review.application.ReviewQueryService;
import com.genie.social.review.application.ReviewViews.PublicReview;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.constraints.Positive;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/products")
public class PublicReviewController {

    private final ReviewQueryService query;
    private final ApiResponseFactory responses;

    public PublicReviewController(ReviewQueryService query, ApiResponseFactory responses) {
        this.query = query;
        this.responses = responses;
    }

    @Operation(summary = "UC-SOC-03 — Đánh giá của sản phẩm (lọc sao / có ảnh, sắp Hữu ích / mới nhất)",
            description = "Phân trang số trang; summary = điểm TB + số đếm theo sao / có ảnh. is_helpful_by_me chỉ có khi "
                    + "gửi token. Đánh giá bị ẩn không trả.")
    @GetMapping("/{id}/reviews")
    public ResponseEntity<PageResponse<PublicReview>> list(@CurrentUser AuthUser me, @PathVariable @Positive long id,
            @RequestParam(required = false) Integer rating, @RequestParam(name = "has_media", required = false) Boolean hasMedia,
            @RequestParam(required = false) String sort, @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        ReviewQueryService.Page r = query.publicList(id, me == null ? null : me.id(), rating, hasMedia, sort, page, size);
        // có token → dữ liệu riêng người xem (is_helpful_by_me): không cho cache dùng chung
        CacheControl cache = me == null ? CacheControl.noCache() : CacheControl.noStore();
        return ResponseEntity.ok().cacheControl(cache).body(responses.pageBody(r.items(), r.pagination(), r.summary()));
    }
}
