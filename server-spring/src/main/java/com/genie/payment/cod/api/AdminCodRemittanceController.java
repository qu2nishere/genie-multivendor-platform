package com.genie.payment.cod.api;

import com.genie.common.api.ApiResponseFactory;
import com.genie.common.security.*;
import com.genie.payment.cod.application.*;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/admin/cod-remittances")
@PreAuthorize("hasAuthority('PROCESS_PAYOUT')")
public class AdminCodRemittanceController {
    private final CodReconciliationService service;
    private final ApiResponseFactory responses;

    @GetMapping
    @Operation(summary="UC-LOG-03 — Danh sách phiên đối soát COD")
    public ResponseEntity<?> list(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="50") int size) {
        return responses.page(service.list(page,size),Map.of());
    }
    @GetMapping("/{id}")
    @Operation(summary="UC-LOG-03 — Chi tiết phiên COD")
    public ResponseEntity<?> detail(@PathVariable long id) { return responses.ok(service.detail(id)); }

    @PostMapping(value="/{id}/reconciliation-preview",consumes="multipart/form-data")
    @Operation(summary="UC-LOG-03 — Đối chiếu bảng kê CSV")
    public ResponseEntity<?> preview(@PathVariable long id,@RequestParam MultipartFile file) throws IOException {
        return responses.ok(service.preview(id,CodStatementParser.parse(file.getBytes())));
    }

    public record Confirmation(@NotBlank @Size(max=255) String statementFileName,
                               @NotEmpty List<CodStatementParser.Line> lines) {}
    @PostMapping("/{id}/confirm")
    @Operation(summary="UC-LOG-03 — Xác nhận tiền thu hộ")
    public ResponseEntity<?> confirm(@PathVariable long id,@CurrentUser AuthUser me,ClientInfo client,
            @RequestHeader("Idempotency-Key") String key,@RequestBody @Valid Confirmation body) {
        if (key.isBlank() || key.length()>100) throw new com.genie.common.error.BusinessException(
                com.genie.common.error.ErrorCode.VALIDATION_FAILED);
        return responses.ok(Map.of("status","DONE","funded_order_count",
                service.confirm(id,body.statementFileName(),body.lines(),me.id(),client)));
    }
}
