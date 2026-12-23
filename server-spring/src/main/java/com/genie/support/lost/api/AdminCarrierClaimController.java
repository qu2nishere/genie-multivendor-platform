// Hàng thất lạc & đòi hãng — UC-LOG-03 luồng phụ (API_SPEC 11.19; plan sửa sổ cái L03.09)
package com.genie.support.lost.api;

import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.api.PageResponse;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.security.AuthUser;
import com.genie.common.security.ClientInfo;
import com.genie.common.security.CurrentUser;
import com.genie.payment.claim.application.CarrierClaimFacade.ClaimView;
import com.genie.support.lost.application.LostParcelQueries;
import com.genie.support.lost.application.LostParcelService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.http.CacheControl;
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

/** Xem: {@code VIEW_FINANCE} / {@code HANDLE_DISPUTE}; xác nhận / bỏ qua: {@code HANDLE_DISPUTE} (S9 — giữ 13 quyền). */
@RestController
@RequestMapping("/api/v1/admin/carrier-claims")
public class AdminCarrierClaimController {

    private static final int MAX_KEY_LENGTH = 100;

    private final LostParcelQueries queries;
    private final LostParcelService service;
    private final ApiResponseFactory responses;

    public AdminCarrierClaimController(LostParcelQueries queries, LostParcelService service, ApiResponseFactory responses) {
        this.queries = queries;
        this.service = service;
        this.responses = responses;
    }

    public record NoteBody(@Size(max = 500) String note) {
    }

    @Operation(summary = "UC-LOG-03 — Khoản đòi hãng (hàng thất lạc / vỡ do hãng)",
            description = "status ∈ PENDING_REVIEW / OPEN / SETTLED / WRITTEN_OFF / DISMISSED; kind ∈ LOST_OUTBOUND / LOST_RETURN / "
                    + "DELIVERED_DAMAGED. Chờ xác minh lên trước. summary.counts theo trạng thái.")
    @GetMapping
    @PreAuthorize("hasAnyAuthority('VIEW_FINANCE', 'HANDLE_DISPUTE')")
    public ResponseEntity<PageResponse<LostParcelQueries.Row>> list(
            @RequestParam(required = false) String status, @RequestParam(required = false) String kind,
            @RequestParam(required = false) String carrier, @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "50") int size) {
        LostParcelQueries.Rows rows = queries.list(status, kind, carrier, page, size);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.pageBody(rows.items(),
                PageResponse.Pagination.of(page, size, rows.total()), Map.of("counts", rows.counts())));
    }

    @Operation(summary = "UC-LOG-03 — Chi tiết khoản đòi: hành trình vận đơn + xem trước tiền khách / shop / sàn")
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('VIEW_FINANCE', 'HANDLE_DISPUTE')")
    public ResponseEntity<ApiResponse<LostParcelQueries.Detail>> detail(@PathVariable long id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.body(queries.detail(id)));
    }

    @Operation(summary = "UC-LOG-03 — Xác nhận thất lạc (🔁 Idempotency-Key)",
            description = "Chiều đi: đơn → CANCELLED (CARRIER_LOST), hoàn khách / nạp ký quỹ COD bằng khoản đòi, giải ngân shop. "
                    + "Khoản đòi → OPEN. Không còn chờ xác minh → 409 GNE-LOG-4093.")
    @PostMapping("/{id}/confirm")
    @PreAuthorize("hasAuthority('HANDLE_DISPUTE')")
    public ResponseEntity<ApiResponse<ClaimView>> confirm(@PathVariable long id, @CurrentUser AuthUser me,
                                                          ClientInfo client, @RequestHeader("Idempotency-Key") String key) {
        requireKey(key);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.body(service.confirm(me.id(), id, client)));
    }

    @Operation(summary = "UC-LOG-03 — Hãng đã tìm thấy hàng: bỏ qua khoản đòi (🔁 Idempotency-Key)",
            description = "Body {note} bắt buộc. Vận đơn về trạng thái trước khi LOST, đơn chạy tiếp.")
    @PostMapping("/{id}/dismiss")
    @PreAuthorize("hasAuthority('HANDLE_DISPUTE')")
    public ResponseEntity<ApiResponse<ClaimView>> dismiss(@PathVariable long id, @CurrentUser AuthUser me, ClientInfo client,
                                                          @RequestHeader("Idempotency-Key") String key,
                                                          @RequestBody(required = false) NoteBody body) {
        requireKey(key);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(responses.body(service.dismiss(me.id(), id, body == null ? null : body.note(), client)));
    }

    private static void requireKey(String key) {
        if (key.isBlank() || key.length() > MAX_KEY_LENGTH) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "Idempotency-Key không hợp lệ.");
        }
    }
}
