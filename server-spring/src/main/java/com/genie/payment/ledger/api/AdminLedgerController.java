// Sổ cái tài chính của Admin Portal — UC-PAY-06 / UC-ADM-06 (API_SPEC 11.9; plan C10 D8, Q04.02)
package com.genie.payment.ledger.api;

import com.genie.common.api.ApiListResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.security.AuthUser;
import com.genie.common.security.CurrentUser;
import com.genie.common.security.RateLimiter;
import com.genie.payment.ledger.application.LedgerEntryQueryService;
import com.genie.payment.ledger.application.LedgerEntryQueryService.LedgerEntryView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Chỉ đọc, quyền {@code VIEW_FINANCE}. */
@RestController
@RequestMapping("/api/v1/admin/ledger-entries")
@PreAuthorize("hasAuthority('VIEW_FINANCE')")
public class AdminLedgerController {

    static final String FILE_NAME = "so-cai-tai-chinh.csv";
    static final int EXPORT_PER_MINUTE = 5;

    private final LedgerEntryQueryService service;
    private final ApiResponseFactory responses;
    private final RateLimiter rateLimiter;
    private final int exportMax;

    public AdminLedgerController(LedgerEntryQueryService service, ApiResponseFactory responses, RateLimiter rateLimiter,
                                 @Value("${genie.ledger.export-max:" + LedgerEntryQueryService.EXPORT_MAX + "}") int exportMax) {
        this.service = service;
        this.responses = responses;
        this.rateLimiter = rateLimiter;
        this.exportMax = exportMax;
    }

    @Operation(summary = "UC-ADM-06 — Tra cứu sổ cái tài chính",
            description = "Sắp seq giảm dần, cursor; lọc event_type, q (tham chiếu / tài khoản), from / to (YYYY-MM-DD giờ VN, "
                    + "bao gồm); limit 1–100 (mặc định 50); summary.debit_total / credit_total của cả bộ lọc. Sai tham số → "
                    + "422 GNE-VAL-4220.")
    @GetMapping
    public ResponseEntity<ApiListResponse<LedgerEntryView>> search(
            @RequestParam(name = "event_type", required = false) String eventType,
            @RequestParam(required = false) String account,
            @Parameter(description = "Mã tham chiếu / tài khoản") @RequestParam(required = false) String q,
            @RequestParam(required = false) String from, @RequestParam(required = false) String to,
            @RequestParam(required = false) String cursor, @RequestParam(required = false) Integer limit) {
        var result = service.search(service.filter(eventType, q, from, to, account), cursor, limit);
        var body = responses.list(result.page(),
                Map.of("debit_total", result.debitTotal(), "credit_total", result.creditTotal()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body.getBody());
    }

    @Operation(summary = "UC-ADM-06 — Xuất sổ cái ra CSV",
            description = "Cùng bộ lọc (không cursor / limit). UTF-8 có BOM, tối đa 100.000 dòng mới nhất — bị cắt thì có header "
                    + "X-Truncated: true. Giới hạn 5 lần / phút / người (429 GNE-RAT-4290).")
    @GetMapping("/export")
    public void export(@RequestParam(name = "event_type", required = false) String eventType,
                       @RequestParam(required = false) String account,
                       @RequestParam(required = false) String q, @RequestParam(required = false) String from,
                       @RequestParam(required = false) String to, @CurrentUser AuthUser me,
                       HttpServletResponse response) throws IOException {
        rateLimiter.check("rl:ledgerexport:" + me.id(), EXPORT_PER_MINUTE, Duration.ofMinutes(1));
        var filter = service.filter(eventType, q, from, to, account);
        boolean truncated = service.count(filter) > exportMax;
        response.setStatus(200);
        response.setContentType("text/csv; charset=UTF-8");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(FILE_NAME).build()
                .toString());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setHeader(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, "Content-Disposition, X-Truncated");
        if (truncated) {
            response.setHeader("X-Truncated", "true");
        }
        service.exportCsv(filter, exportMax, response.getWriter());
    }
}
