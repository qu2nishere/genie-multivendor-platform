// Tất toán sổ cái — UC-PAY-06 luồng phụ (API_SPEC 11.21, 11.19 write-off; plan sửa sổ cái L06.06)
package com.genie.payment.settlement.api;

import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.api.PageResponse;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import com.genie.common.security.AuthUser;
import com.genie.common.security.ClientInfo;
import com.genie.common.security.CurrentUser;
import com.genie.payment.settlement.application.SettlementService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Xem: {@code VIEW_FINANCE} / {@code PROCESS_PAYOUT}; lập / hủy / chấp nhận mất: {@code PROCESS_PAYOUT} (S9). */
@RestController
public class AdminSettlementController {

    private static final int MAX_KEY_LENGTH = 100;

    private final SettlementService service;
    private final ApiResponseFactory responses;

    public AdminSettlementController(SettlementService service, ApiResponseFactory responses) {
        this.service = service;
        this.responses = responses;
    }

    /**
     * Một body cho ba loại phiếu: {@code GATEWAY_PAYOUT} cần {@code bank_transaction_id, gross_amount};
     * {@code CARRIER_PAYMENT} cần {@code carrier, order_ids, invoice_amount}; {@code CARRIER_COMPENSATION} cần
     * {@code bank_transaction_id, allocations, accept_shortfall}.
     */
    public record CreateBody(String kind, Long bankTransactionId, Long grossAmount, String carrier, List<Long> orderIds,
                             Long invoiceAmount, List<SettlementService.Allocation> allocations, Boolean acceptShortfall,
                             @Size(max = 500) String reason) {
    }

    public record ReasonBody(@Size(max = 500) String reason) {
    }

    @Operation(summary = "UC-PAY-06 — Số dư bốn tài khoản trung gian cần tất toán")
    @GetMapping("/api/v1/admin/settlements/balances")
    @PreAuthorize("hasAnyAuthority('VIEW_FINANCE', 'PROCESS_PAYOUT')")
    public ResponseEntity<ApiResponse<SettlementService.Balances>> balances() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.body(service.balances()));
    }

    @Operation(summary = "UC-PAY-06 — Đơn đã đóng ký quỹ còn nợ phí ship của một hãng")
    @GetMapping("/api/v1/admin/settlements/carrier-payables")
    @PreAuthorize("hasAnyAuthority('VIEW_FINANCE', 'PROCESS_PAYOUT')")
    public ResponseEntity<ApiResponse<List<SettlementService.Payable>>> payables(@RequestParam String carrier) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.body(service.carrierPayables(carrier)));
    }

    @Operation(summary = "UC-PAY-06 — Lịch sử phiếu tất toán")
    @GetMapping("/api/v1/admin/settlements")
    @PreAuthorize("hasAnyAuthority('VIEW_FINANCE', 'PROCESS_PAYOUT')")
    public ResponseEntity<PageResponse<SettlementService.View>> list(@RequestParam(required = false) String kind,
                                                                    @RequestParam(required = false) String status,
                                                                    @RequestParam(defaultValue = "1") int page,
                                                                    @RequestParam(defaultValue = "50") int size) {
        SettlementService.Rows rows = service.list(kind, status, page, size);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(responses.pageBody(rows.items(), PageResponse.Pagination.of(page, size, rows.total()), Map.of()));
    }

    @Operation(summary = "UC-PAY-06 — Chi tiết phiếu: dòng chi tiết + bút toán")
    @GetMapping("/api/v1/admin/settlements/{id}")
    @PreAuthorize("hasAnyAuthority('VIEW_FINANCE', 'PROCESS_PAYOUT')")
    public ResponseEntity<ApiResponse<SettlementService.View>> detail(@PathVariable long id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.body(service.detail(id)));
    }

    @Operation(summary = "UC-PAY-06 — Lập phiếu tất toán (🔁 Idempotency-Key)",
            description = "Vượt số dư → 422 GNE-PAY-4222; giao dịch ngân hàng đã dùng → 409 GNE-PAY-4096. Phiếu trả hãng ở PENDING "
                    + "kèm khối transfer (TRST…), SePay báo tiền ra đúng số thì ghi sổ.")
    @PostMapping("/api/v1/admin/settlements")
    @PreAuthorize("hasAuthority('PROCESS_PAYOUT')")
    public ResponseEntity<ApiResponse<SettlementService.View>> create(@CurrentUser AuthUser me, ClientInfo client,
                                                                     @RequestHeader("Idempotency-Key") String key,
                                                                     @Valid @RequestBody CreateBody b) {
        requireKey(key);
        String kind = b.kind() == null ? "" : b.kind().trim().toUpperCase(Locale.ROOT);
        SettlementService.View v = switch (kind) {
            case "GATEWAY_PAYOUT" -> service.gatewayPayout(me.id(), require(b.bankTransactionId(), "bank_transaction_id"),
                    require(b.grossAmount(), "gross_amount"), b.reason(), client);
            case "CARRIER_PAYMENT" -> service.carrierPayment(me.id(), b.carrier(), b.orderIds(),
                    require(b.invoiceAmount(), "invoice_amount"), b.reason(), client);
            case "CARRIER_COMPENSATION" -> service.carrierCompensation(me.id(),
                    require(b.bankTransactionId(), "bank_transaction_id"), b.allocations(),
                    Boolean.TRUE.equals(b.acceptShortfall()), b.reason(), client);
            default -> throw InvalidRequestException.of("kind", "INVALID_VALUE", b.kind(),
                    "kind ∈ GATEWAY_PAYOUT / CARRIER_PAYMENT / CARRIER_COMPENSATION.");
        };
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.body(v));
    }

    @Operation(summary = "UC-PAY-06 — Hủy phiếu trả hãng chưa chuyển khoản")
    @PostMapping("/api/v1/admin/settlements/{id}/cancel")
    @PreAuthorize("hasAuthority('PROCESS_PAYOUT')")
    public ResponseEntity<ApiResponse<SettlementService.View>> cancel(@PathVariable long id, @CurrentUser AuthUser me,
                                                                     ClientInfo client) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.body(service.cancel(me.id(), id, client)));
    }

    @Operation(summary = "UC-PAY-06 — Hãng không đền: chấp nhận mất phần còn lại của khoản đòi (🔁 Idempotency-Key)")
    @PostMapping("/api/v1/admin/carrier-claims/{id}/write-off")
    @PreAuthorize("hasAuthority('PROCESS_PAYOUT')")
    public ResponseEntity<Void> writeOff(@PathVariable long id, @CurrentUser AuthUser me, ClientInfo client,
                                         @RequestHeader("Idempotency-Key") String key,
                                         @Valid @RequestBody(required = false) ReasonBody body) {
        requireKey(key);
        service.writeOff(me.id(), id, body == null ? null : body.reason(), client);
        return ResponseEntity.noContent().build();
    }

    private static long require(Long v, String field) {
        if (v == null) {
            throw InvalidRequestException.of(field, "REQUIRED", null, "Thiếu " + field + ".");
        }
        return v;
    }

    private static void requireKey(String key) {
        if (key.isBlank() || key.length() > MAX_KEY_LENGTH) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "Idempotency-Key không hợp lệ.");
        }
    }
}
