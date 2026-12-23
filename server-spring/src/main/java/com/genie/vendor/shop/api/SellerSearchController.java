package com.genie.vendor.shop.api;

import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.security.AuthUser;
import com.genie.common.security.CurrentUser;
import com.genie.vendor.shop.application.SellerQuickSearchService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Đường dẫn được {@link KycGateInterceptor} mở khi shop chưa VERIFIED (trả rỗng thay vì 403). */
@RestController
@RequestMapping("/api/v1/seller/search")
public class SellerSearchController {

    private final SellerQuickSearchService search;
    private final ApiResponseFactory responses;

    public SellerSearchController(SellerQuickSearchService search, ApiResponseFactory responses) {
        this.search = search;
        this.responses = responses;
    }

    @Operation(summary = "UC-LOG-16, UC-CAT-10 — Tìm nhanh đơn và sản phẩm của shop (tối đa 5 mỗi nhóm)")
    @GetMapping
    public ResponseEntity<ApiResponse<SellerQuickSearchService.Hits>> search(@CurrentUser AuthUser me,
            @RequestParam(required = false) String q, @RequestParam(required = false) Integer limit) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.body(search.search(me.id(), q, limit)));
    }
}
