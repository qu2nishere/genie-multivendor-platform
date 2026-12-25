// Admin › Trả hàng & Hoàn tiền: phân xử, lệnh hoàn, phong tỏa ký quỹ (UC-SUP-03, UC-SUP-04; API_SPEC 11.4; plan C8 D10–D14)
package com.genie.support.dispute.api;

import com.genie.common.api.ApiListResponse;
import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import com.genie.common.security.AuthUser;
import com.genie.common.security.ClientInfo;
import com.genie.common.security.CurrentUser;
import com.genie.support.dispute.application.AdminRefundService;
import com.genie.support.dispute.application.DisputeService;
import com.genie.support.dispute.application.EscrowFreezeService;
import com.genie.support.refund.api.RefundRequestBodies;
import com.genie.support.refund.application.RefundBankAccounts;
import com.genie.support.refund.application.RefundQueries;
import com.genie.support.refund.application.RefundViews;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasAuthority('HANDLE_DISPUTE')")
public class AdminDisputeController {

    private final DisputeService disputes;
    private final AdminRefundService refunds;
    private final EscrowFreezeService escrows;
    private final RefundQueries queries;
    private final RefundBankAccounts banks;
    private final ApiResponseFactory responses;

    public AdminDisputeController(DisputeService disputes, AdminRefundService refunds, EscrowFreezeService escrows,
                                  RefundQueries queries, RefundBankAccounts banks, ApiResponseFactory responses) {
        this.disputes = disputes;
        this.refunds = refunds;
        this.escrows = escrows;
        this.queries = queries;
        this.banks = banks;
        this.responses = responses;
    }

    @Operation(summary = "UC-SUP-03 — Hàng chờ phân xử (status ∈ OPEN, AWAITING_RETURN, REFUNDED, DENIED; summary.counts)")
    @GetMapping("/disputes")
    public ResponseEntity<ApiListResponse<RefundViews.Dispute>> list(@RequestParam(required = false) String status,
                                                                     @RequestParam(defaultValue = "1") int page,
                                                                     @RequestParam(defaultValue = "50") int size) {
        return responses.page(queries.adminPage(status, page, size), queries.adminCounts());
    }

    @Operation(summary = "UC-SUP-03 — Chi tiết tranh chấp (bằng chứng hai bên, ký quỹ, lệnh hoàn)")
    @GetMapping("/disputes/{id}")
    public ResponseEntity<ApiResponse<RefundViews.Dispute>> detail(@PathVariable long id) {
        return responses.ok(view(id));
    }

    @Operation(summary = "UC-SUP-03 — Thực thi phán quyết (outcome ∈ REFUND_NOW, RETURN_THEN_REFUND, DENY, CARRIER_FAULT; "
            + "verdict bắt buộc)")
    @PostMapping("/disputes/{id}/resolve")
    public ResponseEntity<ApiResponse<RefundViews.Dispute>> resolve(@CurrentUser AuthUser me, @PathVariable long id,
                                                                    @RequestBody RefundRequestBodies.Resolve b,
                                                                    ClientInfo client) {
        disputes.resolve(me.id(), id, b == null ? null : b.outcome(), b == null ? null : b.verdict(), client);
        return responses.ok(view(id));
    }

    @Operation(summary = "UC-SUP-03 — Hàng đã về kho shop → hoàn tiền")
    @PostMapping("/disputes/{id}/confirm-return-received")
    public ResponseEntity<ApiResponse<RefundViews.Dispute>> confirmReturnReceived(@CurrentUser AuthUser me,
                                                                                  @PathVariable long id) {
        disputes.confirmReturnReceived(me.id(), id);
        return responses.ok(view(id));
    }

    @Operation(summary = "UC-SUP-03 — Mở lại phán quyết có lợi cho khách chưa hoàn (trong 24 giờ) → OPEN")
    @PostMapping("/disputes/{id}/reopen")
    public ResponseEntity<ApiResponse<RefundViews.Dispute>> reopen(@CurrentUser AuthUser me, @PathVariable long id) {
        disputes.reopen(me.id(), id);
        return responses.ok(view(id));
    }

    @Operation(summary = "UC-SUP-04 — Hỏi lại VNPay trạng thái lệnh hoàn (querydr)")
    @PostMapping("/refunds/{id}/sync")
    public ResponseEntity<ApiResponse<RefundViews.RefundBlock>> sync(@PathVariable long id) {
        return responses.ok(refunds.sync(id));
    }

    @Operation(summary = "UC-SUP-04 — Thử lại lệnh hoàn VNPay FAILED (🔁 Idempotency-Key)")
    @PostMapping("/refunds/{id}/retry")
    public ResponseEntity<ApiResponse<RefundViews.RefundBlock>> retry(@CurrentUser AuthUser me, @PathVariable long id,
                                                                      @RequestHeader(value = "Idempotency-Key",
                                                                              required = false) String key) {
        return responses.ok(refunds.retry(me.id(), id, key));
    }

    @Operation(summary = "UC-SUP-04 — VNPay từ chối hoàn: nhập tài khoản của khách, đổi sang chuyển khoản tay (hỏi VNPay trước)")
    @PostMapping("/refunds/{id}/switch-to-transfer")
    public ResponseEntity<ApiResponse<RefundViews.RefundBlock>> switchToTransfer(
            @CurrentUser AuthUser me, @PathVariable long id,
            @RequestBody(required = false) RefundRequestBodies.SwitchToTransferBody b,
            ClientInfo client) {
        if (b == null) {
            throw InvalidRequestException.of("bank_code", "REQUIRED", null, "Nhập tài khoản ngân hàng của khách.");
        }
        return responses.ok(refunds.switchToTransfer(me.id(), id,
                banks.validate(b.bankCode(), b.accountNumber(), b.accountHolder()), b.gatewayCheck(), client));
    }

    @Operation(summary = "UC-SUP-04 — Xác nhận đã chuyển khoản tay (VietQR / COD; webhook SePay TRRF… cũng tự đánh dấu)")
    @PostMapping("/refunds/{id}/mark-transferred")
    public ResponseEntity<ApiResponse<RefundViews.RefundBlock>> markTransferred(
            @PathVariable long id, @RequestBody(required = false) RefundRequestBodies.BankReference b) {
        return responses.ok(refunds.markTransferred(id, b == null ? null : b.bankReference()));
    }

    @Operation(summary = "UC-SUP-03 — Phong tỏa ký quỹ (lý do bắt buộc; đã giải ngân / hoàn → 409 GNE-PAY-4093)")
    @PostMapping("/escrows/{id}/freeze")
    public ResponseEntity<ApiResponse<EscrowFreezeService.EscrowStatusView>> freeze(@CurrentUser AuthUser me,
                                                                                    @PathVariable long id,
                                                                                    @RequestBody(required = false)
                                                                                    RefundRequestBodies.Reason b,
                                                                                    ClientInfo client) {
        return responses.ok(escrows.freeze(me.id(), id, b == null ? null : b.reason(), client));
    }

    @Operation(summary = "UC-SUP-03 — Gỡ phong tỏa ký quỹ (về trạng thái trước)")
    @PostMapping("/escrows/{id}/unfreeze")
    public ResponseEntity<ApiResponse<EscrowFreezeService.EscrowStatusView>> unfreeze(@CurrentUser AuthUser me,
                                                                                      @PathVariable long id,
                                                                                      ClientInfo client) {
        return responses.ok(escrows.unfreeze(me.id(), id, client));
    }

    private RefundViews.Dispute view(long id) {
        return queries.byId(id).map(queries::dispute).orElseThrow(() -> new BusinessException(ErrorCode.REFUND_NOT_FOUND));
    }
}
