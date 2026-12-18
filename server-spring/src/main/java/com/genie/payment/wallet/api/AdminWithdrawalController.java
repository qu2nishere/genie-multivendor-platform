// Xử lý rút tiền phía Admin — UC-ADM-05 (API_SPEC 11.6; plan C9 D9–D11, N4) — quyền PROCESS_PAYOUT (Finance Officer)
package com.genie.payment.wallet.api;

import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.api.PageResponse;
import com.genie.common.security.AuthUser;
import com.genie.common.security.ClientInfo;
import com.genie.common.security.CurrentUser;
import com.genie.payment.wallet.application.WithdrawalService;
import com.genie.payment.wallet.application.WithdrawalService.AdminWithdrawalRow;
import com.genie.payment.wallet.application.WithdrawalService.Approved;
import com.genie.payment.wallet.application.WithdrawalService.Transfer;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Đặt trong module {@code payment} vì {@code admin} không được import {@code payment} (vòng payment → vendor → admin — N4,
 * tiền lệ đối soát COD / sổ cái). Không có bước "đang chuyển" ({@code PROCESSING}) trong TLCN.
 */
@RestController
@RequestMapping("/api/v1/admin/withdrawals")
@PreAuthorize("hasAuthority('PROCESS_PAYOUT')")
public class AdminWithdrawalController {

    private final WithdrawalService service;
    private final ApiResponseFactory responses;

    public AdminWithdrawalController(WithdrawalService service, ApiResponseFactory responses) {
        this.service = service;
        this.responses = responses;
    }

    public record Status(String status) {
    }

    public record RejectBody(String reasonCode, @Size(max = 400) String note) {
    }

    public record CompleteBody(@Size(max = 100) String bankReference) {
    }

    @Operation(summary = "UC-ADM-05 — Danh sách lệnh rút tiền",
            description = "status ∈ PENDING / APPROVED / PROCESSING / COMPLETED / REJECTED / UNCONFIRMED (đã duyệt chi quá 24 "
                    + "giờ chưa có xác nhận chuyển khoản); bỏ trống = tất cả (chờ duyệt trước). summary: pending_count, "
                    + "payable_amount (chờ duyệt của shop VERIFIED), blocked_amount (shop chưa VERIFIED), unconfirmed_count.")
    @GetMapping
    public ResponseEntity<PageResponse<AdminWithdrawalRow>> list(@RequestParam(required = false) String status,
                                                                 @RequestParam(defaultValue = "1") int page,
                                                                 @RequestParam(defaultValue = "50") int size) {
        WithdrawalService.AdminList l = service.list(status, page, size);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(responses.pageBody(l.items(), PageResponse.Pagination.of(page, size, l.totalItems()), l.summary()));
    }

    @Operation(summary = "UC-ADM-05 — Duyệt chi (PENDING → APPROVED) và lấy khối chuyển khoản",
            description = "409 GNE-WAL-4092 shop chưa VERIFIED; 409 GNE-WAL-4094 lệnh không còn chờ duyệt. Trả số tài khoản đầy "
                    + "đủ, nội dung TRWD…, ảnh VietQR. SePay báo tiền ra đúng nội dung + số tiền → tự COMPLETED.")
    @PostMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<Approved>> approve(@PathVariable long id, @CurrentUser AuthUser me) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.body(service.approve(id, me.id())));
    }

    @Operation(summary = "UC-ADM-05 — Mở lại khối \"Chờ chuyển khoản\"")
    @GetMapping("/{id}/transfer")
    public ResponseEntity<ApiResponse<Transfer>> transfer(@PathVariable long id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.body(service.transfer(id)));
    }

    @Operation(summary = "UC-ADM-05 — Từ chối lệnh rút (tiền trả về số dư khả dụng)",
            description = "reason_code ∈ ACCOUNT_MISMATCH / OPEN_DISPUTE / SUSPICIOUS / OTHER (OTHER bắt buộc note) — sai → 422 "
                    + "GNE-VAL-4220. Từ PENDING hoặc APPROVED; khác → 409 GNE-WAL-4094. Ghi nhật ký PAYOUT_REJECTED.")
    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<Status>> reject(@PathVariable long id, @CurrentUser AuthUser me, ClientInfo client,
                                                      @Valid @RequestBody RejectBody body) {
        String status = service.reject(id, body.reasonCode(), body.note(), me.id(), client);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.body(new Status(status)));
    }

    @Operation(summary = "UC-ADM-05 — Xác nhận tay đã chuyển khoản",
            description = "bank_reference = mã giao dịch ngân hàng (bắt buộc). Chỉ khi APPROVED / PROCESSING (khác → 409 "
                    + "GNE-WAL-4094). Trừ ví (DEBIT_WITHDRAWAL), sổ cái PAYOUT_SETTLE, nhật ký PAYOUT_APPROVED, email shop.")
    @PostMapping("/{id}/complete")
    public ResponseEntity<ApiResponse<Status>> complete(@PathVariable long id, @CurrentUser AuthUser me, ClientInfo client,
                                                        @Valid @RequestBody CompleteBody body) {
        String status = service.completeManually(id, body.bankReference(), me.id(), client);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.body(new Status(status)));
    }
}
