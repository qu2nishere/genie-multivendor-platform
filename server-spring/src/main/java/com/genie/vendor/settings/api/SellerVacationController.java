package com.genie.vendor.settings.api;

import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.security.AuthUser;
import com.genie.common.security.CurrentUser;
import com.genie.vendor.settings.application.VacationService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Chế độ nghỉ của shop — UC-VND-19 (API_SPEC 10.11). Mở cả khi shop chưa VERIFIED (cổng KYC — {@code KycGateInterceptor}). */
@RestController
@RequestMapping("/api/v1/seller/vacation")
public class SellerVacationController {

    private final VacationService vacations;
    private final ApiResponseFactory responses;

    public SellerVacationController(VacationService vacations, ApiResponseFactory responses) {
        this.vacations = vacations;
        this.responses = responses;
    }

    public record VacationBody(@NotNull OffsetDateTime endsAt, @Size(max = 300) String message) {
    }

    @Operation(summary = "UC-VND-19 — Bật / cập nhật chế độ tạm nghỉ",
            description = "ends_at ≤ 30 ngày tới; còn đơn chưa bàn giao → 409 GNE-VND-4092 {pending_order_codes}; ngày sai → "
                    + "422 GNE-VND-4224. Đang nghỉ → chỉ đổi ngày mở lại / lời nhắn.")
    @PutMapping
    public ResponseEntity<ApiResponse<VacationService.Vacation>> start(@CurrentUser AuthUser me,
                                                                      @Valid @RequestBody VacationBody body) {
        VacationService.Vacation v = vacations.start(me.id(), body.endsAt(), body.message());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.ok(v).getBody());
    }

    @Operation(summary = "UC-VND-19 — Mở bán lại (tắt chế độ tạm nghỉ)")
    @DeleteMapping
    public ResponseEntity<Void> end(@CurrentUser AuthUser me) {
        vacations.end(me.id());
        return ResponseEntity.noContent().build();
    }
}
