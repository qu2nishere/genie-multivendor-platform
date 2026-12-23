// Giao dịch ngân hàng chưa khớp — UC-PAY-06 (API_SPEC 11.20; plan sửa sổ cái L02.06)
package com.genie.payment.sepay.api;

import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.api.PageResponse;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.payment.sepay.application.BankRematchService;
import io.swagger.v3.oas.annotations.Operation;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Xem: {@code VIEW_FINANCE} hoặc {@code PROCESS_PAYOUT}; khớp lại: {@code PROCESS_PAYOUT} (S9 — giữ 13 quyền). */
@RestController
@RequestMapping("/api/v1/admin/bank-transactions")
public class AdminBankTransactionController {

    private static final int MAX_KEY_LENGTH = 100;

    private final BankRematchService service;
    private final ApiResponseFactory responses;

    public AdminBankTransactionController(BankRematchService service, ApiResponseFactory responses) {
        this.service = service;
        this.responses = responses;
    }

    @Operation(summary = "UC-PAY-06 — Giao dịch ngân hàng theo trạng thái (mặc định UNMATCHED)",
            description = "status ∈ UNMATCHED / MATCHED / IGNORED; type ∈ IN / OUT. Mỗi dòng có note gốc, reason (mã tách khỏi "
                    + "note: ERROR, AMOUNT_MISMATCH, NO_CODE…), retry_count, auto_retry (job còn tự thử).")
    @GetMapping
    @PreAuthorize("hasAnyAuthority('VIEW_FINANCE', 'PROCESS_PAYOUT')")
    public ResponseEntity<PageResponse<BankRematchService.Row>> list(
            @RequestParam(required = false) String status, @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "50") int size) {
        BankRematchService.Rows rows = service.list(status, type, page, size);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(responses.pageBody(rows.items(), PageResponse.Pagination.of(page, size, rows.total()), Map.of()));
    }

    @Operation(summary = "UC-PAY-06 — Khớp lại một giao dịch (🔁 Idempotency-Key)",
            description = "Chạy lại bước khớp nội dung. Đã MATCHED → trả nguyên trạng. Lệch số tiền / sai mã → vẫn UNMATCHED, "
                    + "note mới.")
    @PostMapping("/{id}/rematch")
    @PreAuthorize("hasAuthority('PROCESS_PAYOUT')")
    public ResponseEntity<ApiResponse<BankRematchService.Row>> rematch(@PathVariable long id,
                                                                       @RequestHeader("Idempotency-Key") String key) {
        if (key.isBlank() || key.length() > MAX_KEY_LENGTH) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "Idempotency-Key không hợp lệ.");
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.body(service.rematchByStaff(id)));
    }
}
