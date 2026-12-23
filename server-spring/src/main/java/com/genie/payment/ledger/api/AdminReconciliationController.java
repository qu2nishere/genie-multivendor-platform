// Chạy tay đối soát ví / sổ cái — UC-PAY-06 (plan sửa sổ cái L08.02)
package com.genie.payment.ledger.api;

import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.payment.ledger.application.LedgerReconciliationJob;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** Cùng lượt với job 02:00: trả báo cáo, lệch thì gửi một bản tin {@code ESCROW_DISCREPANCY}. */
@RestController
@PreAuthorize("hasAuthority('VIEW_FINANCE')")
public class AdminReconciliationController {

    private final LedgerReconciliationJob job;
    private final ApiResponseFactory responses;

    public AdminReconciliationController(LedgerReconciliationJob job, ApiResponseFactory responses) {
        this.job = job;
        this.responses = responses;
    }

    @Operation(summary = "UC-PAY-06 — Chạy tay đối soát hằng đêm",
            description = "findings: mã phép kiểm → mã đối tượng lệch (VENDOR_PAYABLE_MISMATCH, CLOSED_ESCROW_LIABILITY, "
                    + "STUCK_HELD_ESCROW, UNMATCHED_OUTGOING, REFUND_PENDING_TOO_LONG, LOST_WITHOUT_CLAIM, "
                    + "CLAIM_LEDGER_MISMATCH, CUSTOMER_REFUND_MISMATCH).")
    @PostMapping("/api/v1/admin/ledger-reconciliation")
    public ResponseEntity<ApiResponse<LedgerReconciliationJob.Report>> run() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.body(job.run()));
    }
}
