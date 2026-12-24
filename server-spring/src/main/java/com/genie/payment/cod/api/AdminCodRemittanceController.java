// Đối soát COD phía Admin (API_SPEC 11.7; UC-LOG-03 luồng phụ; plan C4 H07.03) — quyền PROCESS_PAYOUT (Finance Officer)
package com.genie.payment.cod.api;

import com.genie.common.api.ApiListResponse;
import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.security.AuthUser;
import com.genie.common.security.ClientInfo;
import com.genie.common.security.CurrentUser;
import com.genie.payment.cod.application.CodReconciliationService;
import com.genie.payment.cod.application.CodStatementParser;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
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
import org.springframework.web.multipart.MultipartFile;

/** Danh sách / chi tiết trả dòng {@code cod_remittances} (read-model, khuôn API 11.7). */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/admin/cod-remittances")
@PreAuthorize("hasAuthority('PROCESS_PAYOUT')")
public class AdminCodRemittanceController {

    private static final int MAX_KEY_LENGTH = 100;

    private final CodReconciliationService service;
    private final ApiResponseFactory responses;

    public record Confirmation(@NotBlank @Size(max = 255) String statementFileName,
                               @NotEmpty List<CodStatementParser.Line> lines) {
    }

    public record Confirmed(String status, int fundedOrderCount) {
    }

    @Operation(summary = "UC-LOG-03 — Danh sách phiên đối soát COD")
    @GetMapping
    public ResponseEntity<ApiListResponse<Map<String, Object>>> list(
            @RequestParam(required = false) CodReconciliationService.RemittanceFilter status,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "50") int size) {
        return responses.page(service.list(status, page, size), service.waitingSummary());
    }

    @Operation(summary = "UC-LOG-03 — Chi tiết phiên đối soát COD")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> detail(@PathVariable long id) {
        return responses.ok(service.detail(id));
    }

    @Operation(summary = "UC-LOG-03 — Đối chiếu bảng kê CSV (lệch tổng → 422 GNE-LOG-4221 kèm bảng)")
    @PostMapping(value = "/{id}/reconciliation-preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<CodReconciliationService.Preview>> preview(@PathVariable long id,
                                                                                 @RequestParam MultipartFile file)
            throws IOException {
        return responses.ok(service.preview(id, CodStatementParser.parse(file.getBytes())));
    }

    @Operation(summary = "UC-LOG-03 — Xác nhận tiền thu hộ (🔁 Idempotency-Key; mọi dòng phải khớp)")
    @PostMapping("/{id}/confirm")
    public ResponseEntity<ApiResponse<Confirmed>> confirm(@PathVariable long id, @CurrentUser AuthUser me,
                                                          ClientInfo client,
                                                          @RequestHeader("Idempotency-Key") String key,
                                                          @RequestBody @Valid Confirmation body) {
        if (key.isBlank() || key.length() > MAX_KEY_LENGTH) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "Idempotency-Key không hợp lệ.");
        }
        int funded = service.confirm(id, body.statementFileName(), body.lines(), me.id(), client);
        return responses.ok(new Confirmed("DONE", funded));
    }
}
