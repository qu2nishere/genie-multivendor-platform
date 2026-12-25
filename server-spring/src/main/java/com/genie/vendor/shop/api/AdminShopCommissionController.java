// API 11.8 — Hoa hồng riêng của shop (plan 2026-12-23 rà soát F05). UPDATE_COMMISSION.
package com.genie.vendor.shop.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.genie.common.api.ApiListResponse;
import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.error.InvalidRequestException;
import com.genie.common.security.AuthUser;
import com.genie.common.security.ClientInfo;
import com.genie.common.security.CurrentUser;
import com.genie.vendor.shop.application.ShopCommissionService;
import com.genie.vendor.shop.application.ShopCommissionService.ShopCommission;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code PATCH} nhận {@code { rate: 0–8 | null, reason }} — {@code rate} phải có mặt ({@code null} = bỏ mức riêng, thiếu
 * khóa → {@code 422}, tránh bỏ nhầm thỏa thuận). Shop không có hoặc chưa duyệt → {@code 404}.
 */
@RestController
@Validated
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasAuthority('UPDATE_COMMISSION')")
public class AdminShopCommissionController {

    private final ShopCommissionService commissions;
    private final ApiResponseFactory responses;

    public AdminShopCommissionController(ShopCommissionService commissions, ApiResponseFactory responses) {
        this.commissions = commissions;
        this.responses = responses;
    }

    @Operation(summary = "UC-CAT-14 — Shop có hoa hồng riêng / tìm shop để đặt")
    @GetMapping("/shop-commissions")
    public ResponseEntity<ApiListResponse<ShopCommission>> list(
            @RequestParam(required = false) @Size(max = 100) String q,
            @RequestParam(defaultValue = "1") @Min(1) @Max(10_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return responses.page(commissions.list(q, page, size), null);
    }

    @Operation(summary = "UC-CAT-14 — Đặt / bỏ hoa hồng riêng của shop")
    @PatchMapping("/shops/{shopId}/commission")
    public ResponseEntity<ApiResponse<ShopCommission>> change(@CurrentUser AuthUser me, @PathVariable long shopId,
                                                              @RequestBody JsonNode body, ClientInfo client) {
        JsonNode rate = body.get("rate");
        if (rate == null || !(rate.isNull() || rate.isNumber())) {
            throw InvalidRequestException.of("rate", rate == null ? "REQUIRED" : "INVALID_FORMAT",
                    rate == null ? null : rate.asText(), "rate là số phần trăm, hoặc null để bỏ mức riêng.");
        }
        JsonNode reason = body.get("reason");
        return responses.ok(commissions.change(shopId, rate.isNull() ? null : rate.decimalValue(),
                reason == null || reason.isNull() ? null : reason.asText(), me.id(), client));
    }
}
