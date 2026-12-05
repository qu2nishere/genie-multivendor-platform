// Seller › Khuyến mãi › Flash Sale (API_SPEC 10.7; UC-PRO-05 b2; plan C6 D13, X06.03)
package com.genie.promotion.flashsale.api;

import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.security.AuthUser;
import com.genie.common.security.CurrentUser;
import com.genie.promotion.flashsale.application.FlashSaleRegistrationService;
import com.genie.promotion.flashsale.application.FlashSaleViews;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** {@code /seller/**} đã yêu cầu VENDOR + shop {@code VERIFIED}. Item luôn gắn shop của người gọi. */
@RestController
@RequestMapping("/api/v1/seller/flash-sales")
public class SellerFlashSaleController {

    private final FlashSaleRegistrationService service;
    private final ApiResponseFactory responses;

    public SellerFlashSaleController(FlashSaleRegistrationService service, ApiResponseFactory responses) {
        this.service = service;
        this.responses = responses;
    }

    public record RegisterRequest(Long productId, Long variantId, Long flashPrice, Integer flashStock) {
    }

    @Operation(summary = "UC-PRO-05 — Chiến dịch Flash Sale đang mở đăng ký",
            description = "registrable=true (mặc định): còn hạn đăng ký; false: thêm chiến dịch shop đã đăng ký.")
    @GetMapping
    public ResponseEntity<ApiResponse<List<FlashSaleViews.RegistrableCampaign>>> list(@CurrentUser AuthUser me,
            @RequestParam(defaultValue = "true") boolean registrable) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(responses.ok(service.list(me.id(), registrable)).getBody());
    }

    @Operation(summary = "UC-PRO-05 — Sản phẩm / SKU đăng ký được",
            description = "reference_price = giá bán hiện tại; max_flash_price = 85%; stock = tồn khả dụng.")
    @GetMapping("/{id}/eligible-products")
    public ResponseEntity<ApiResponse<List<FlashSaleViews.EligibleProduct>>> eligible(@CurrentUser AuthUser me,
            @PathVariable @Positive long id) {
        return responses.ok(service.eligibleProducts(me.id(), id));
    }

    @Operation(summary = "UC-PRO-05 — Sản phẩm shop đã đăng ký vào chiến dịch")
    @GetMapping("/{id}/items")
    public ResponseEntity<ApiResponse<List<FlashSaleViews.SellerItem>>> items(@CurrentUser AuthUser me,
            @PathVariable @Positive long id) {
        return responses.ok(service.items(me.id(), id));
    }

    @Operation(summary = "UC-PRO-05 — Đăng ký sản phẩm vào Flash Sale (upsert)",
            description = "variant_id (hoặc product_id khi sản phẩm 1 phân loại); 422 GNE-PRO-4221 giá > 85% / suất ngoài "
                    + "1..tồn; 422 GNE-PRO-4223 quá hạn / quá số sản phẩm.")
    @PostMapping("/{id}/items")
    public ResponseEntity<ApiResponse<FlashSaleViews.SellerItem>> register(@CurrentUser AuthUser me,
            @PathVariable @Positive long id, @RequestBody RegisterRequest body) {
        return responses.created(service.register(me.id(), id, new FlashSaleRegistrationService.RegisterCommand(
                body.productId(), body.variantId(), body.flashPrice(), body.flashStock())));
    }
}
