// Khối FLASH SALE trang chủ (API_SPEC 5.16; UC-PRO-06; plan C6 D18, X06.04)
package com.genie.promotion.flashsale.api;

import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.promotion.flashsale.application.PublicFlashSaleService;
import io.swagger.v3.oas.annotations.Operation;
import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/flash-sales")
public class PublicFlashSaleController {

    private final PublicFlashSaleService service;
    private final ApiResponseFactory responses;

    public PublicFlashSaleController(PublicFlashSaleService service, ApiResponseFactory responses) {
        this.service = service;
        this.responses = responses;
    }

    @Operation(summary = "UC-PRO-06 — Flash Sale đang chạy (hoặc sắp mở trong 24 giờ)",
            description = "Không có → data: null. items = $ProductCard (price = giá Flash, flash_sale {sold_count, "
                    + "total_count}); variants: product_id → {variant_id, flash_price}. Cache 30 giây.")
    @GetMapping("/current")
    public ResponseEntity<ApiResponse<PublicFlashSaleService.Current>> current(
            @RequestParam(required = false) Integer limit) {
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofSeconds(30)).cachePublic())
                .body(responses.ok(service.current(limit)).getBody());
    }
}
