// Hoàn khoản trả trùng / trả trễ — khách và Admin (API_SPEC 11.22; plan sửa sổ cái L05.06)
package com.genie.payment.refund.api;

import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.api.PageResponse;
import com.genie.common.security.AuthUser;
import com.genie.common.security.CurrentUser;
import com.genie.payment.refund.application.CustomerRefunds;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CustomerRefundController {

    private final CustomerRefunds service;
    private final ApiResponseFactory responses;

    public CustomerRefundController(CustomerRefunds service, ApiResponseFactory responses) {
        this.service = service;
        this.responses = responses;
    }

    public record AccountBody(@Size(max = 20) String bankCode, @Size(max = 30) String accountNumber,
                              @Size(max = 100) String accountHolder) {
    }

    public record TransferredBody(@Size(max = 100) String bankReference) {
    }

    /** Khách không thấy bản rõ tài khoản (chỉ bản che). */
    public record MineView(long id, String code, String purpose, String method, String status, long amount,
                           String sourcePaymentCode, boolean needsAccount, String accountMasked) {
        static MineView of(CustomerRefunds.View v) {
            return new MineView(v.id(), v.code(), v.purpose(), v.method(), v.status(), v.amount(), v.sourcePaymentCode(),
                    v.needsAccount(), v.accountMasked());
        }
    }

    @Operation(summary = "UC-SUP-04 — Lệnh hoàn khoản trả trùng / trả trễ của tôi")
    @GetMapping("/api/v1/me/payment-refunds")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<MineView>>> mine(@CurrentUser AuthUser me) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(responses.body(service.mine(me.id()).stream().map(MineView::of).toList()));
    }

    @Operation(summary = "UC-SUP-04 — Nhập tài khoản nhận lại tiền (lệnh chuyển khoản tay)",
            description = "Chỉ chủ khoản tiền (khác → 404). Lưu bản mã hóa và bản che số; báo nhân viên chuyển khoản TRDP…")
    @PutMapping("/api/v1/me/payment-refunds/{id}/payout-account")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<MineView>> saveAccount(@CurrentUser AuthUser me, @PathVariable long id,
                                                             @Valid @RequestBody AccountBody body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.body(MineView.of(
                service.saveAccount(me.id(), id, body.bankCode(), body.accountNumber(), body.accountHolder()))));
    }

    @Operation(summary = "UC-SUP-04 — Lệnh hoàn trả trùng / trả trễ (Admin)",
            description = "purpose ∈ DUPLICATE_PAYMENT / LATE_PAYMENT; status ∈ PENDING / SUCCESS / FAILED. Có bản rõ tài khoản "
                    + "để nhân viên chuyển khoản.")
    @GetMapping("/api/v1/admin/payment-refunds")
    @PreAuthorize("hasAnyAuthority('VIEW_FINANCE', 'HANDLE_DISPUTE', 'PROCESS_PAYOUT')")
    public ResponseEntity<PageResponse<CustomerRefunds.View>> list(@RequestParam(required = false) String purpose,
                                                                   @RequestParam(required = false) String status,
                                                                   @RequestParam(defaultValue = "1") int page,
                                                                   @RequestParam(defaultValue = "50") int size) {
        CustomerRefunds.Rows rows = service.list(purpose, status, page, size);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(responses.pageBody(rows.items(), PageResponse.Pagination.of(page, size, rows.total()), Map.of()));
    }

    @Operation(summary = "UC-SUP-04 — Gọi VNPay hoàn lệnh trả trùng (lệnh dữ liệu cũ chờ bấm)")
    @PostMapping("/api/v1/admin/payment-refunds/{id}/execute")
    @PreAuthorize("hasAnyAuthority('HANDLE_DISPUTE', 'PROCESS_PAYOUT')")
    public ResponseEntity<ApiResponse<CustomerRefunds.View>> execute(@PathVariable long id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.body(service.execute(id)));
    }

    @Operation(summary = "UC-SUP-04 — Xác nhận đã chuyển khoản hoàn trả trùng (SePay TRDP… cũng tự xác nhận)")
    @PostMapping("/api/v1/admin/payment-refunds/{id}/mark-transferred")
    @PreAuthorize("hasAnyAuthority('HANDLE_DISPUTE', 'PROCESS_PAYOUT')")
    public ResponseEntity<ApiResponse<CustomerRefunds.View>> markTransferred(@PathVariable long id,
                                                                             @Valid @RequestBody(required = false)
                                                                             TransferredBody body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(responses.body(service.markTransferred(id, body == null ? null : body.bankReference())));
    }
}
