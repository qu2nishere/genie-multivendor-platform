// Đơn hàng của shop (API_SPEC 10.3; UC-LOG-16, 01, 15, 02; plan C4 H03.02, H04.04, H05.02, H05.03)
package com.genie.order.order.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.genie.common.api.ApiListResponse;
import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.security.AuthUser;
import com.genie.common.security.ClientInfo;
import com.genie.common.security.CurrentUser;
import com.genie.order.order.application.OrderLifecycleService;
import com.genie.order.order.application.SellerOrderQuery;
import com.genie.order.order.application.SellerShipments;
import com.genie.shipping.carrier.application.CarrierGateway.Quote;
import com.genie.shipping.carrier.application.CarrierGateway.Waybill;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Quyền VENDOR + cổng KYC {@code VERIFIED} ({@code KycGateInterceptor}); sở hữu đơn kiểm ở service (đơn shop khác → 404).
 * Danh sách / chi tiết trả JSON dựng sẵn bằng SQL ({@link SellerOrderQuery} — read-model, đúng khuôn API 10.3).
 */
@RestController
@RequestMapping("/api/v1/seller/orders")
@RequiredArgsConstructor
public class SellerOrderController {

    private final OrderLifecycleService lifecycle;
    private final SellerOrderQuery query;
    private final SellerShipments shipments;
    private final ApiResponseFactory responses;

    public record Rejection(@NotNull OrderLifecycleService.Reason reasonCode, @Size(max = 500) String note) {
    }

    public record Handover(String carrier) {
    }

    @Operation(summary = "UC-LOG-01 — Danh sách đơn của shop (tab, tìm, ngày đặt, sắp, trang + summary.counts)")
    @GetMapping
    public ResponseEntity<ApiListResponse<JsonNode>> list(@CurrentUser AuthUser me,
                                                          @RequestParam(defaultValue = "ALL") String tab,
                                                          @RequestParam(defaultValue = "") String q,
                                                          @RequestParam(required = false) String from,
                                                          @RequestParam(required = false) String to,
                                                          @RequestParam(defaultValue = "NEWEST") String sort,
                                                          @RequestParam(defaultValue = "1") int page,
                                                          @RequestParam(defaultValue = "20") int size) {
        SellerOrderQuery.Listing result = query.list(me.id(), tab, q.trim(),
                SellerOrderQuery.Placed.between(from, to), sort, page, size);
        return responses.page(result.page(), Map.of("counts", result.counts()));
    }

    @Operation(summary = "UC-LOG-01 — Chi tiết đơn của shop")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<JsonNode>> detail(@CurrentUser AuthUser me, @PathVariable long id) {
        return responses.ok(query.detail(me.id(), id));
    }

    @Operation(summary = "UC-LOG-16 — Shop xác nhận đơn hàng")
    @PostMapping("/{id}/confirm")
    public ResponseEntity<ApiResponse<Void>> confirm(@CurrentUser AuthUser me, @PathVariable long id,
                                                     ClientInfo client) {
        lifecycle.confirm(me.id(), id, client);
        return responses.ok(null);
    }

    @Operation(summary = "UC-LOG-16 — Shop từ chối đơn hàng")
    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<Void>> reject(@CurrentUser AuthUser me, @PathVariable long id,
                                                    @Valid @RequestBody Rejection body, ClientInfo client) {
        lifecycle.reject(me.id(), id, body.reasonCode(), body.note(), client);
        return responses.ok(null);
    }

    @Operation(summary = "UC-LOG-01 — Shop bắt đầu chuẩn bị hàng")
    @PostMapping("/{id}/prepare")
    public ResponseEntity<ApiResponse<Void>> prepare(@CurrentUser AuthUser me, @PathVariable long id,
                                                     ClientInfo client) {
        lifecycle.prepare(me.id(), id, client);
        return responses.ok(null);
    }

    @Operation(summary = "UC-LOG-03 — Shop giao lại đơn hàng bị hãng hoàn về",
            description = "RETURNED_AWAITING_ACTION → PREPARING; sau đó tạo vận đơn mới như bình thường (phí vận đơn mới shop "
                    + "chịu, trừ khi giải ngân). Sai trạng thái → 409 GNE-ORD-4092.")
    @PostMapping("/{id}/redeliver")
    public ResponseEntity<ApiResponse<Void>> redeliver(@CurrentUser AuthUser me, @PathVariable long id,
                                                       ClientInfo client) {
        lifecycle.redeliver(me.id(), id, client);
        return responses.ok(null);
    }

    @Operation(summary = "UC-LOG-03 — Shop xác nhận kết thúc đơn hàng hoàn về và hoàn tiền cho khách",
            description = "RETURNED_AWAITING_ACTION → RETURNED_TO_VENDOR; trả hàng về kho; đơn online → hoàn tiền tự động; "
                    + "COD → đóng ký quỹ chưa thu. Sai trạng thái → 409 GNE-ORD-4092.")
    @PostMapping("/{id}/confirm-return-refund")
    public ResponseEntity<ApiResponse<Void>> confirmReturnRefund(@CurrentUser AuthUser me, @PathVariable long id,
                                                                 ClientInfo client) {
        lifecycle.confirmReturnRefund(me.id(), id, client);
        return responses.ok(null);
    }

    @Operation(summary = "UC-LOG-15 — Báo giá các hãng shop bật, đánh dấu hãng đề xuất")
    @GetMapping("/{id}/shipping-quotes")
    public ResponseEntity<ApiResponse<List<Quote>>> quotes(@CurrentUser AuthUser me, @PathVariable long id) {
        return responses.ok(shipments.quotes(me.id(), id));
    }

    @Operation(summary = "UC-LOG-02 — Tạo vận đơn và bàn giao hãng (🔁 Idempotency-Key)")
    @PostMapping("/{id}/shipments")
    public ResponseEntity<ApiResponse<Waybill>> handover(@CurrentUser AuthUser me, @PathVariable long id,
                                                         @RequestHeader(value = "Idempotency-Key", required = false)
                                                         String key,
                                                         @RequestBody(required = false) Handover body,
                                                         ClientInfo client) {
        String carrier = body == null ? null : body.carrier();
        return responses.created(shipments.create(me.id(), id, carrier, key, client));
    }

    @Operation(summary = "UC-LOG-02 — In phiếu gửi hàng PDF A6")
    @GetMapping(value = "/{id}/shipping-label", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> label(@CurrentUser AuthUser me, @PathVariable long id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename("phieu-" + id + ".pdf").build().toString())
                .body(shipments.label(me.id(), id));
    }
}
