package com.genie.order.order.api;

import com.genie.common.api.ApiListResponse;
import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.api.CursorPage;
import com.genie.common.security.AuthUser;
import com.genie.common.security.ClientInfo;
import com.genie.common.security.CurrentUser;
import com.genie.order.order.application.BuyerOrderQuery;
import com.genie.order.order.application.BuyerOrderViews;
import com.genie.order.order.application.OrderLifecycleService;
import io.swagger.v3.oas.annotations.Operation;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Đơn mua của khách — UC-ORD-09, 10, 11 (API_SPEC 7.1–7.4; plan 2026-11-30 C5). Chỉ người mua (BuyerOnlyFilter). */
@RestController
@RequestMapping("/api/v1/me/orders")
public class OrderController {

    private final BuyerOrderQuery query;
    private final OrderLifecycleService lifecycle;
    private final ApiResponseFactory responses;

    public OrderController(BuyerOrderQuery query, OrderLifecycleService lifecycle, ApiResponseFactory responses) {
        this.query = query;
        this.lifecycle = lifecycle;
        this.responses = responses;
    }

    @Operation(summary = "UC-ORD-09 — Đơn mua (tab theo status_group, cursor)",
            description = "status_group ∈ TO_PAY, SHIPPING, TO_RECEIVE, COMPLETED, RETURN, CANCELLED (bỏ trống = tất cả — "
                    + "API_SPEC 16.3); shop_id = vendor_profiles.id; limit mặc định 10, tối đa 50. summary.counts đếm mọi "
                    + "nhóm trên toàn bộ đơn của người gọi. Tài khoản nội bộ → 403 GNE-ORD-4031.")
    @GetMapping
    public ResponseEntity<ApiListResponse<BuyerOrderViews.Summary>> list(
            @CurrentUser AuthUser me,
            @RequestParam(name = "status_group", required = false) String statusGroup,
            @RequestParam(name = "shop_id", required = false) Long shopId,
            @RequestParam(name = "cursor", required = false) String cursor,
            @RequestParam(name = "limit", required = false) Integer limit) {
        CursorPage<BuyerOrderViews.Summary> page = query.list(me.id(), BuyerOrderQuery.StatusGroup.parse(statusGroup),
                shopId, cursor, limit);
        ResponseEntity<ApiListResponse<BuyerOrderViews.Summary>> r = responses.list(page,
                Map.of("counts", query.counts(me.id())));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(r.getBody());
    }

    @Operation(summary = "UC-ORD-09 — Theo dõi đơn (hành trình, mốc, nút được phép)",
            description = "Đơn không tồn tại hoặc không phải của người gọi → 404 GNE-ORD-4041.")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BuyerOrderViews.Detail>> detail(@CurrentUser AuthUser me, @PathVariable long id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(responses.ok(query.detail(me.id(), id)).getBody());
    }

    @Operation(summary = "UC-ORD-10 — Khách hủy đơn",
            description = "Hủy được trước khi có vận đơn: online PAID / CONFIRMED / PREPARING, COD PENDING_PAYMENT / CONFIRMED "
                    + "/ PREPARING. Online chưa trả: phiên một đơn → tự hủy phiên; phiên nhiều đơn → 409 GNE-ORD-4092 "
                    + "details.hint = CANCEL_SESSION (gọi POST /me/checkout-sessions/{id}/cancel). Khác → 409 GNE-ORD-4092 "
                    + "hint RETURN_AFTER_DELIVERY / ALREADY_CANCELLED. note bắt buộc khi reason_code = OTHER.")
    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<BuyerOrderViews.CancelResult>> cancel(@CurrentUser AuthUser me, @PathVariable long id,
                                                                           @RequestBody CancelRequest body,
                                                                           ClientInfo client) {
        CancelRequest b = body == null ? new CancelRequest(null, null) : body;
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(responses.ok(lifecycle.cancelByCustomer(me.id(), id, b.reasonCode(), b.note(), client)).getBody());
    }

    @Operation(summary = "UC-ORD-11 — Khách xác nhận đã nhận hàng",
            description = "DELIVERED / PAID (COD đã giao): ký quỹ HELD → COMPLETED + giải ngân ngay (escrow_released = true); "
                    + "COD chưa đối soát → chỉ ghi nhận (message = COD_AWAITING_REMITTANCE). Gọi lại khi đã COMPLETED → kết "
                    + "quả cũ. Chưa giao → 409 GNE-ORD-4095; có yêu cầu trả hàng đang mở → 4095 hint RETURN_IN_PROGRESS.")
    @PostMapping("/{id}/confirm-receipt")
    public ResponseEntity<ApiResponse<BuyerOrderViews.ConfirmResult>> confirmReceipt(@CurrentUser AuthUser me,
                                                                                    @PathVariable long id,
                                                                                    ClientInfo client) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(responses.ok(lifecycle.confirmReceipt(me.id(), id, client)).getBody());
    }

    @Operation(summary = "UC-ORD-10 — Khách hủy đơn hàng bị hãng hoàn về và nhận lại tiền",
            description = "Chỉ khi RETURNED_AWAITING_ACTION (shop chưa giao lại): → RETURNED_TO_VENDOR; đơn online → hoàn tiền "
                    + "tự động; COD → không thu tiền. Sai trạng thái → 409 GNE-ORD-4092; đơn của người khác → 404 GNE-ORD-4041.")
    @PostMapping("/{id}/refund-returned")
    public ResponseEntity<ApiResponse<Void>> refundReturned(@CurrentUser AuthUser me, @PathVariable long id,
                                                            ClientInfo client) {
        lifecycle.refundReturnedByCustomer(me.id(), id, client);
        return responses.ok(null);
    }
}
