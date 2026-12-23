package com.genie.catalog.brand.api;

import com.genie.catalog.brand.application.BrandService;
import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import io.swagger.v3.oas.annotations.Operation;
import java.time.Duration;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Dấu tích ở bộ lọc Thương hiệu (API_SPEC 5.18; plan 2026-12-23 rà soát F07.02). */
@RestController
@RequestMapping("/api/v1/public/brands")
public class PublicBrandController {

    private static final CacheControl CACHE = CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic();

    private final BrandService brands;
    private final ApiResponseFactory responses;

    public PublicBrandController(BrandService brands, ApiResponseFactory responses) {
        this.brands = brands;
        this.responses = responses;
    }

    @Operation(summary = "UC-CAT-05 — Thương hiệu đã xác minh, theo tên")
    @GetMapping("/verified")
    public ResponseEntity<ApiResponse<List<BrandService.VerifiedBrand>>> verified() {
        return ResponseEntity.ok().cacheControl(CACHE).body(responses.body(brands.verified()));
    }
}
