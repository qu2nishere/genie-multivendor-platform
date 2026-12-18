// Admin › Flash Sale (API_SPEC 11.15; UC-PRO-05; plan C6 D12, X06.02)
package com.genie.promotion.flashsale.api;

import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.security.AuthUser;
import com.genie.common.security.ClientInfo;
import com.genie.common.security.CurrentUser;
import com.genie.promotion.flashsale.application.FlashSaleAdminService;
import com.genie.promotion.flashsale.application.FlashSaleViews;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code MANAGE_VOUCHER}. Mọi thao tác ghi nhật ký {@code FLASH_SALE_*}. */
@RestController
@RequestMapping("/api/v1/admin/flash-sales")
@PreAuthorize("hasAuthority('MANAGE_VOUCHER')")
public class AdminFlashSaleController {

    private final FlashSaleAdminService service;
    private final ApiResponseFactory responses;

    public AdminFlashSaleController(FlashSaleAdminService service, ApiResponseFactory responses) {
        this.service = service;
        this.responses = responses;
    }

    public record CreateRequest(String name, OffsetDateTime startsAt, OffsetDateTime endsAt, Integer maxItemsPerShop,
                                LocalDate registrationDeadline) {
    }

    public record ReviewRequest(String status, String note) {
    }

    @Operation(summary = "UC-PRO-05 — Danh sách chiến dịch Flash Sale sàn")
    @GetMapping
    public ResponseEntity<ApiResponse<List<FlashSaleViews.CampaignRow>>> list() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.ok(service.list()).getBody());
    }

    @Operation(summary = "UC-PRO-05 — Chi tiết chiến dịch + sản phẩm shop đăng ký",
            description = "items[].reference_price = giá bán hiện tại; meets_discount_rule = giá Flash ≤ 85%.")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<FlashSaleViews.CampaignDetail>> get(@PathVariable @Positive long id) {
        return responses.ok(service.get(id));
    }

    @Operation(summary = "UC-PRO-05 — Tạo chiến dịch Flash Sale (DRAFT)",
            description = "Khung giờ ≤ 24 giờ, ở tương lai; hạn đăng ký từ hôm nay, không sau ngày bắt đầu; "
                    + "chồng giờ chiến dịch khác → 409 GNE-PRO-4094.")
    @PostMapping
    public ResponseEntity<ApiResponse<FlashSaleViews.CampaignDetail>> create(@CurrentUser AuthUser me,
            @RequestBody CreateRequest body, ClientInfo client) {
        return responses.created(service.create(me.id(), new FlashSaleAdminService.CreateCommand(body.name(),
                body.startsAt(), body.endsAt(), body.maxItemsPerShop(), body.registrationDeadline()), client));
    }

    @Operation(summary = "UC-PRO-05 — Duyệt / từ chối sản phẩm đăng ký",
            description = "Chỉ khi DRAFT (409 GNE-PRO-4095); duyệt khi giá Flash không thấp hơn ≥ 15% → 422 GNE-PRO-4221.")
    @PatchMapping("/{id}/items/{itemId}")
    public ResponseEntity<ApiResponse<FlashSaleViews.CampaignDetail>> review(@CurrentUser AuthUser me,
            @PathVariable @Positive long id, @PathVariable @Positive long itemId, @RequestBody ReviewRequest body,
            ClientInfo client) {
        return responses.ok(service.reviewItem(me.id(), id, itemId, body.status(), body.note(), client));
    }

    @Operation(summary = "UC-PRO-05 — Lên lịch chiến dịch (SCHEDULED)",
            description = "Cần ≥ 1 sản phẩm đã duyệt — 422 GNE-PRO-4224. Cron mở / đóng đúng giờ (1 phút).")
    @PostMapping("/{id}/schedule")
    public ResponseEntity<ApiResponse<FlashSaleViews.CampaignDetail>> schedule(@CurrentUser AuthUser me,
            @PathVariable @Positive long id, ClientInfo client) {
        return responses.ok(service.schedule(me.id(), id, client));
    }

    @Operation(summary = "UC-PRO-05 — Kết thúc sớm / hủy lịch chiến dịch")
    @PostMapping("/{id}/end")
    public ResponseEntity<ApiResponse<FlashSaleViews.CampaignDetail>> end(@CurrentUser AuthUser me,
            @PathVariable @Positive long id, ClientInfo client) {
        return responses.ok(service.end(me.id(), id, client));
    }
}
