// Khách đánh giá dòng hàng đã mua — POST /me/reviews (UC-SOC-03; API_SPEC 7.9; plan 2026-11-28 C7 R03.02)
package com.genie.social.review.api;

import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.security.AuthUser;
import com.genie.common.security.CurrentUser;
import com.genie.social.review.application.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me/reviews")
public class MeReviewController {

    private final ReviewService reviews;
    private final ApiResponseFactory responses;

    public MeReviewController(ReviewService reviews, ApiResponseFactory responses) {
        this.reviews = reviews;
        this.responses = responses;
    }

    /** API 7.9 — {@code content} giới hạn sau khi bỏ HTML ở service (1.000 ký tự); ở đây chặn thân quá lớn. */
    public record CreateRequest(@NotNull @Positive Long orderItemId,
                                @NotNull @Min(1) @Max(5) Integer rating,
                                @Size(max = 5000) String content,
                                @Size(max = ReviewService.MAX_IMAGES) List<@Size(max = 500) String> imageObjectKeys,
                                @Size(max = 500) String videoObjectKey,
                                Boolean isAnonymous) {
    }

    @Operation(summary = "UC-SOC-03 — Đánh giá sản phẩm đã mua & tải ảnh thực tế",
            description = "Dòng hàng của đơn COMPLETED thuộc người gọi; ≤ 5 ảnh + 1 video (khóa tmp/ đã tải qua presigned); "
                    + "+50 Điểm khi có ảnh / video. 409 GNE-SOC-4091 đã đánh giá, 409 GNE-SOC-4092 đơn chưa hoàn tất, "
                    + "404 GNE-ORD-4041 dòng hàng không thuộc bạn.")
    @PostMapping
    public ResponseEntity<ApiResponse<ReviewService.Created>> create(@CurrentUser AuthUser me,
                                                                     @Valid @RequestBody CreateRequest body) {
        return responses.created(reviews.create(me.id(), new ReviewService.CreateCommand(body.orderItemId(),
                body.rating(), body.content(), body.imageObjectKeys(), body.videoObjectKey(),
                Boolean.TRUE.equals(body.isAnonymous()))));
    }
}
