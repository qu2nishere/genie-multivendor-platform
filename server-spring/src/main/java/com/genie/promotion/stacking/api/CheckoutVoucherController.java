// Voucher Picker ở Giỏ hàng / Thanh toán (API_SPEC 6.9; UC-PRO-03, UC-PRO-04; plan C6 D7, X03.03)
package com.genie.promotion.stacking.api;

import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.security.AuthUser;
import com.genie.common.security.CurrentUser;
import com.genie.promotion.stacking.application.VoucherPickerService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Đường dẫn thuộc nhóm mua hàng ({@code BuyerOnlyFilter}): tài khoản nội bộ → {@code 403 GNE-ORD-4031}. */
@RestController
@RequestMapping("/api/v1/me/checkout")
public class CheckoutVoucherController {

    private final VoucherPickerService picker;
    private final ApiResponseFactory responses;

    public CheckoutVoucherController(VoucherPickerService picker, ApiResponseFactory responses) {
        this.picker = picker;
        this.responses = responses;
    }

    public record ShopVoucher(@NotNull Long shopId, @NotNull Long voucherId) {
    }

    public record Selection(Long platformVoucherId, Long freeshipVoucherId, List<@Valid ShopVoucher> shopVouchers) {
    }

    /** Hãng khách đang chọn cho một shop (cùng hình dạng {@code carriers} của 6.8). */
    public record ShopCarrier(@NotNull Long shopId, @NotNull @Size(max = 30) String carrier) {
    }

    /** Thân 6.9. {@code current_selection} trống → coi như bộ tốt nhất (giống 6.8 khi chưa chạm Picker). */
    public record PickerRequest(@NotEmpty @Size(max = 100) List<@NotNull @Positive Long> cartItemIds,
                                @Positive Long addressId, String scope, Long shopId,
                                @Valid Selection currentSelection, @Size(max = 50) String code,
                                List<@Valid ShopCarrier> carriers) {
    }

    @Operation(summary = "UC-PRO-04 — Danh sách voucher cho Voucher Picker (dùng được / lý do / số giảm ước tính)",
            description = "scope ∈ PLATFORM (sàn + freeship), SHOP (cần shop_id); code → chỉ mã đó, không có → 404 "
                    + "GNE-VCH-4041. ineligible_reason ∈ NO_MATCHING_ITEMS, MIN_ORDER_NOT_MET, NOT_STARTED, EXPIRED, "
                    + "DISABLED, OUT_OF_QUOTA, USER_LIMIT_REACHED, BUDGET_EXHAUSTED, NOT_IN_WALLET, SHOP_MISMATCH, "
                    + "NO_SHIPPING_FEE, SHOP_ALREADY_FREESHIP, STACKING_LIMIT.")
    @PostMapping("/applicable-vouchers")
    public ResponseEntity<ApiResponse<List<VoucherPickerService.Option>>> list(@CurrentUser AuthUser me,
                                                                             @Valid @RequestBody PickerRequest req) {
        VoucherPickerService.Current current = null;
        if (req.currentSelection() != null) {
            Map<Long, Long> shops = new LinkedHashMap<>();
            if (req.currentSelection().shopVouchers() != null) {
                req.currentSelection().shopVouchers().forEach(s -> shops.put(s.shopId(), s.voucherId()));
            }
            current = new VoucherPickerService.Current(req.currentSelection().platformVoucherId(),
                    req.currentSelection().freeshipVoucherId(), shops);
        }
        Map<Long, String> carriers = new LinkedHashMap<>();
        if (req.carriers() != null) {
            req.carriers().forEach(c -> carriers.put(c.shopId(), c.carrier()));
        }
        var list = picker.list(me.id(), req.cartItemIds(), req.addressId(), req.scope(), req.shopId(), current,
                req.code(), carriers);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.ok(list).getBody());
    }
}
