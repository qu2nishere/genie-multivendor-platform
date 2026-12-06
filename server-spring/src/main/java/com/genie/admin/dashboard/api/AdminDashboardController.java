// Dashboard sàn + hàng chờ việc — UC-ADM-06 (API_SPEC 11.1, 11.2; plan C10 D12, Q04.01)
package com.genie.admin.dashboard.api;

import com.genie.admin.dashboard.application.AdminDashboardService;
import com.genie.common.api.ApiListResponse;
import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.security.AuthUser;
import com.genie.common.security.CurrentUser;
import com.genie.common.security.RateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Khối tiền ({@code finance}, {@code gmv-chart}, {@code export}) cần {@code VIEW_FINANCE}; khối vận hành
 * ({@code operations}, {@code growing-shops}) cần {@code VIEW_DASHBOARD} — cột GMV của shop tăng trưởng chỉ trả khi có thêm
 * {@code VIEW_FINANCE}. {@code /admin/queues} mọi nhân viên, chỉ khóa thuộc quyền mình.
 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminDashboardController {

    static final int EXPORT_PER_MINUTE = 5;

    private final AdminDashboardService service;
    private final ApiResponseFactory responses;
    private final RateLimiter rateLimiter;

    public AdminDashboardController(AdminDashboardService service, ApiResponseFactory responses, RateLimiter rateLimiter) {
        this.service = service;
        this.responses = responses;
        this.rateLimiter = rateLimiter;
    }

    @Operation(summary = "UC-ADM-06 — Doanh thu & ký quỹ toàn sàn theo tháng",
            description = "GMV, hoa hồng, chi phí voucher sàn (so tháng trước), chi phí Điểm, phí cổng, lợi nhuận ròng, tiền đang "
                    + "giữ, tiền chờ xử lý, shop GMV cao nhất. month = YYYY-MM (mặc định tháng hiện tại). Cache 5 phút.")
    @PreAuthorize("hasAuthority('VIEW_FINANCE')")
    @GetMapping("/dashboard/finance")
    public ResponseEntity<ApiResponse<AdminDashboardService.Finance>> finance(@RequestParam(required = false) String month) {
        return noStore(service.finance(month));
    }

    @Operation(summary = "UC-ADM-06 — Biểu đồ GMV (7 ngày / các tuần trong tháng / 6 tháng)")
    @PreAuthorize("hasAuthority('VIEW_FINANCE')")
    @GetMapping("/dashboard/gmv-chart")
    public ResponseEntity<ApiResponse<AdminDashboardService.GmvChart>> gmvChart(
            @Parameter(description = "7d, weekly, 6m") @RequestParam(required = false) String range,
            @RequestParam(required = false) String month) {
        return noStore(service.gmvChart(range, month));
    }

    @Operation(summary = "UC-ADM-06 — Vận hành: đơn đang chạy, đơn kết thúc 30 ngày, sản phẩm bán chạy")
    @PreAuthorize("hasAuthority('VIEW_DASHBOARD')")
    @GetMapping("/dashboard/operations")
    public ResponseEntity<ApiResponse<AdminDashboardService.Operations>> operations() {
        return noStore(service.operations());
    }

    @Operation(summary = "UC-ADM-06 — Shop tăng trưởng (30 ngày so 30 ngày trước)",
            description = "Lọc ngành (gồm ngành con), tìm tên shop không dấu; trang số, size 1–50 (mặc định 5). gmv chỉ có khi "
                    + "người gọi có VIEW_FINANCE.")
    @PreAuthorize("hasAuthority('VIEW_DASHBOARD')")
    @GetMapping("/dashboard/growing-shops")
    public ResponseEntity<ApiListResponse<AdminDashboardService.GrowingShop>> growingShops(
            @RequestParam(name = "category_id", required = false) Long categoryId,
            @RequestParam(required = false) String q, @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        var result = service.growingShops(categoryId, q, page, size, permissions().contains("VIEW_FINANCE"));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.page(result, null).getBody());
    }

    @Operation(summary = "UC-ADM-06 — Xuất báo cáo tháng ra CSV",
            description = "Các khối của màn + chi tiết đơn đã giao trong tháng; bao-cao-MM-YYYY.csv UTF-8 có BOM. "
                    + "Giới hạn 5 lần / phút / người (429 GNE-RAT-4290).")
    @PreAuthorize("hasAuthority('VIEW_FINANCE')")
    @GetMapping("/dashboard/export")
    public void export(@RequestParam(required = false) String month, @CurrentUser AuthUser me,
                       HttpServletResponse response) throws IOException {
        rateLimiter.check("rl:dashboardexport:" + me.id(), EXPORT_PER_MINUTE, Duration.ofMinutes(1));
        String fileName = service.exportFileName(month);
        response.setStatus(200);
        response.setContentType("text/csv; charset=UTF-8");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(fileName).build()
                .toString());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setHeader(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, "Content-Disposition");
        service.exportCsv(month, response.getWriter());
    }

    @Operation(summary = "UC-ADM-06 — Hàng chờ việc của nhân viên",
            description = "Chỉ trả khóa thuộc quyền người gọi: kyc_pending (REVIEW_KYC), products_pending (MANAGE_CATALOG), "
                    + "disputes_open (HANDLE_DISPUTE), withdrawals_pending / withdrawals_blocked / cod_remittances_waiting "
                    + "(PROCESS_PAYOUT). Không cache.")
    @GetMapping("/queues")
    public ResponseEntity<ApiResponse<Map<String, Long>>> queues() {
        return noStore(service.queues(permissions()));
    }

    private static Set<String> permissions() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return a == null ? Set.of()
                : a.getAuthorities().stream().map(GrantedAuthority::getAuthority).collect(Collectors.toSet());
    }

    private <T> ResponseEntity<ApiResponse<T>> noStore(T data) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(responses.body(data));
    }
}
