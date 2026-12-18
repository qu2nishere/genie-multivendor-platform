// Khách: yêu cầu trả hàng / hoàn tiền (UC-SUP-01, UC-SUP-03; API_SPEC 7.5–7.8, D19; plan C8 U03.01–U03.02)
package com.genie.support.refund.api;

import com.genie.common.api.ApiListResponse;
import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.security.AuthUser;
import com.genie.common.security.ClientInfo;
import com.genie.common.security.CurrentUser;
import com.genie.support.refund.application.RefundAmounts;
import com.genie.support.refund.application.RefundQueries;
import com.genie.support.refund.application.RefundRequestService;
import com.genie.support.refund.application.RefundViews;
import io.swagger.v3.oas.annotations.Operation;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me/refund-requests")
public class MeRefundController {

    private final RefundRequestService service;
    private final RefundQueries queries;
    private final ApiResponseFactory responses;
    private final Clock clock;

    public MeRefundController(RefundRequestService service, RefundQueries queries, ApiResponseFactory responses,
                              Clock clock) {
        this.service = service;
        this.queries = queries;
        this.responses = responses;
        this.clock = clock;
    }

    @Operation(summary = "UC-SUP-01 — Gửi yêu cầu trả hàng / hoàn tiền (🔁 Idempotency-Key)",
            description = "Đơn của người gọi đã giao ≤ 7 ngày (DELIVERED / COD PAID / PARTIALLY_REFUNDED), không có yêu cầu "
                    + "đang mở; ≥ 1 ảnh + ≥ 1 video (trừ NOT_RECEIVED) → 422 GNE-SUP-4221; quá hạn / đang mở → 409 "
                    + "GNE-SUP-4092; số lượng vượt → 422 GNE-SUP-4222; refund_bank bắt buộc khi đơn VietQR / COD.")
    @PostMapping
    public ResponseEntity<ApiResponse<RefundViews.Buyer>> create(@CurrentUser AuthUser me, ClientInfo client,
                                                                 @RequestHeader(value = "Idempotency-Key", required = false)
                                                                 String key,
                                                                 @RequestBody RefundRequestBodies.Create body) {
        RefundRequestBodies.Create b = body == null
                ? new RefundRequestBodies.Create(null, null, null, null, null, null, null) : body;
        List<RefundAmounts.Request> items = b.items() == null ? List.of() : b.items().stream()
                .map(i -> new RefundAmounts.Request(i.orderItemId() == null ? 0 : i.orderItemId(),
                        i.quantity() == null ? 0 : i.quantity())).toList();
        List<String> keys = b.evidence() == null ? List.of()
                : b.evidence().stream().map(RefundRequestBodies.EvidenceBody::objectKey).toList();
        RefundRequestBodies.BankBody bank = b.refundBank();
        long id = service.create(me.id(), new RefundRequestService.CreateCommand(b.orderId(), b.requestType(),
                b.reasonCode(), b.note(), items, keys, bank == null ? null : bank.bankCode(),
                bank == null ? null : bank.accountNumber(), bank == null ? null : bank.accountHolder()), key, client);
        return responses.created(RefundQueries.buyer(row(me, id)));
    }

    @Operation(summary = "UC-SUP-01 — Yêu cầu trả hàng của tôi (mới nhất trước)")
    @GetMapping
    public ResponseEntity<ApiListResponse<RefundViews.Buyer>> list(@CurrentUser AuthUser me,
                                                                   @RequestParam(defaultValue = "1") int page,
                                                                   @RequestParam(defaultValue = "20") int size) {
        return responses.page(queries.buyerPage(me.id(), page, size), Map.of());
    }

    @Operation(summary = "UC-SUP-01 — Chi tiết yêu cầu (món, bằng chứng link ký 10 phút, hạn, nút được phép)")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RefundViews.BuyerDetail>> detail(@CurrentUser AuthUser me, @PathVariable long id) {
        RefundQueries.Row r = row(me, id);
        List<String> actions = RefundRequestService.actions(r.status(), r.shopRejectedAt(), OffsetDateTime.now(clock));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(responses.ok(queries.buyerDetail(r, actions)).getBody());
    }

    @Operation(summary = "UC-SUP-01 — Bổ sung bằng chứng (chỉ khi AWAITING_EVIDENCE → REQUESTED, shop có lại 48 giờ)")
    @PostMapping("/{id}/evidence")
    public ResponseEntity<ApiResponse<RefundViews.Buyer>> evidence(@CurrentUser AuthUser me, @PathVariable long id,
                                                                   @RequestBody RefundRequestBodies.Evidence body) {
        service.addEvidence(me.id(), id, body == null ? List.of() : body.keys());
        return responses.ok(RefundQueries.buyer(row(me, id)));
    }

    @Operation(summary = "UC-SUP-03 — Khiếu nại lên Sàn (SHOP_REJECTED trong 48 giờ / AWAITING_EVIDENCE → DISPUTED)")
    @PostMapping("/{id}/escalate")
    public ResponseEntity<ApiResponse<RefundViews.StatusOnly>> escalate(@CurrentUser AuthUser me, @PathVariable long id) {
        service.escalate(me.id(), id);
        return responses.ok(new RefundViews.StatusOnly(id, row(me, id).status()));
    }

    @Operation(summary = "UC-SUP-02 — Chấp nhận shop từ chối (đóng yêu cầu, đơn về COMPLETED)")
    @PostMapping("/{id}/accept-rejection")
    public ResponseEntity<ApiResponse<RefundViews.StatusOnly>> acceptRejection(@CurrentUser AuthUser me,
                                                                              @PathVariable long id, ClientInfo client) {
        service.acceptRejection(me.id(), id, client);
        return responses.ok(new RefundViews.StatusOnly(id, row(me, id).status()));
    }

    private RefundQueries.Row row(AuthUser me, long id) {
        return queries.forCustomer(id, me.id())
                .orElseThrow(() -> new BusinessException(ErrorCode.REFUND_NOT_FOUND));
    }
}
