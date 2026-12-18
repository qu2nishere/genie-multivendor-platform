// Shop: Đơn hàng › Trả hàng (UC-SUP-02; API_SPEC 10.4; plan C8 D4, D6, U04.01)
package com.genie.support.refund.api;

import com.genie.common.api.ApiListResponse;
import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.security.AuthUser;
import com.genie.common.security.ClientInfo;
import com.genie.common.security.CurrentUser;
import com.genie.support.refund.application.RefundQueries;
import com.genie.support.refund.application.RefundViews;
import com.genie.support.refund.application.SellerRefundService;
import io.swagger.v3.oas.annotations.Operation;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Mọi thao tác trả {@code 200} với yêu cầu đã cập nhật; sai bước → {@code 409 GNE-SUP-4093}; không phải của shop → 404. */
@RestController
@RequestMapping("/api/v1/seller/refund-requests")
public class SellerRefundController {

    private final SellerRefundService service;
    private final RefundQueries queries;
    private final ApiResponseFactory responses;

    public SellerRefundController(SellerRefundService service, RefundQueries queries, ApiResponseFactory responses) {
        this.service = service;
        this.queries = queries;
        this.responses = responses;
    }

    @Operation(summary = "UC-SUP-02 — Yêu cầu trả hàng của shop (lọc status, mới nhất trước)")
    @GetMapping
    public ResponseEntity<ApiListResponse<RefundViews.Seller>> list(@CurrentUser AuthUser me,
                                                                    @RequestParam(required = false) String status,
                                                                    @RequestParam(defaultValue = "1") int page,
                                                                    @RequestParam(defaultValue = "20") int size) {
        return responses.page(queries.sellerPage(me.id(), status, page, size), Map.of());
    }

    @Operation(summary = "UC-SUP-02 — Chi tiết yêu cầu (bằng chứng link ký 10 phút)")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RefundViews.Seller>> detail(@CurrentUser AuthUser me, @PathVariable long id) {
        return responses.ok(view(me, id));
    }

    @Operation(summary = "UC-SUP-02 — Yêu cầu khách bổ sung bằng chứng (một lần — 409 GNE-SUP-4091)")
    @PostMapping("/{id}/request-evidence")
    public ResponseEntity<ApiResponse<RefundViews.Seller>> requestEvidence(@CurrentUser AuthUser me, @PathVariable long id,
                                                                           @RequestBody RefundRequestBodies.Message b) {
        service.requestEvidence(me.id(), id, b == null ? null : b.message());
        return responses.ok(view(me, id));
    }

    @Operation(summary = "UC-SUP-02 — Đồng ý: APPROVE_REFUND_ONLY (hoàn ngay) / APPROVE_WITH_RETURN (vận đơn chiều về)")
    @PostMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<RefundViews.Seller>> approve(@CurrentUser AuthUser me, @PathVariable long id,
                                                                   @RequestBody RefundRequestBodies.Resolution b,
                                                                   ClientInfo client) {
        service.approve(me.id(), id, b == null ? null : b.resolution(), client);
        return responses.ok(view(me, id));
    }

    @Operation(summary = "UC-SUP-02 — Từ chối (khách có 48 giờ khiếu nại lên Sàn)")
    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<RefundViews.Seller>> reject(@CurrentUser AuthUser me, @PathVariable long id,
                                                                  @RequestBody RefundRequestBodies.Reason b) {
        service.reject(me.id(), id, b == null ? null : b.reason());
        return responses.ok(view(me, id));
    }

    @Operation(summary = "UC-SUP-03 — Nhờ Sàn phân xử")
    @PostMapping("/{id}/escalate")
    public ResponseEntity<ApiResponse<RefundViews.Seller>> escalate(@CurrentUser AuthUser me, @PathVariable long id) {
        service.escalate(me.id(), id);
        return responses.ok(view(me, id));
    }

    @Operation(summary = "UC-SUP-02 — Đã nhận hàng hoàn (APPROVED → hoàn tiền)")
    @PostMapping("/{id}/confirm-return-received")
    public ResponseEntity<ApiResponse<RefundViews.Seller>> confirmReturnReceived(@CurrentUser AuthUser me,
                                                                                 @PathVariable long id) {
        service.confirmReturnReceived(me.id(), id);
        return responses.ok(view(me, id));
    }

    @Operation(summary = "UC-SUP-03 — Shop gửi bằng chứng (trước khi sàn phân xử)")
    @PostMapping("/{id}/evidence")
    public ResponseEntity<ApiResponse<RefundViews.Seller>> evidence(@CurrentUser AuthUser me, @PathVariable long id,
                                                                    @RequestBody RefundRequestBodies.Evidence b) {
        service.addEvidence(me.id(), id, b == null ? List.of() : b.keys());
        return responses.ok(view(me, id));
    }

    private RefundViews.Seller view(AuthUser me, long id) {
        return queries.forVendor(id, me.id()).map(queries::seller)
                .orElseThrow(() -> new BusinessException(ErrorCode.REFUND_NOT_FOUND));
    }
}
