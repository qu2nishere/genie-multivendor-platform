package com.genie.order.order.api;

import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.common.security.*;
import com.genie.order.order.application.OrderLifecycleService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/seller/orders")
@RequiredArgsConstructor
public class SellerOrderController {
    private final OrderLifecycleService lifecycle;
    private final ApiResponseFactory responses;

    @Operation(summary = "UC-LOG-16 — Shop xác nhận đơn hàng")
    @PostMapping("/{id}/confirm")
    public ResponseEntity<ApiResponse<Void>> confirm(@CurrentUser AuthUser me, @PathVariable long id, ClientInfo client) {
        lifecycle.confirm(me.id(), id, client);
        return responses.ok(null);
    }

    private final com.genie.order.order.application.SellerOrderQuery query;

    @Operation(summary = "UC-LOG-01 — Danh sách đơn của shop")
    @GetMapping
    public ResponseEntity<com.genie.common.api.ApiListResponse<com.fasterxml.jackson.databind.JsonNode>> list(
            @CurrentUser AuthUser me, @RequestParam(defaultValue = "ALL") String tab,
            @RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "NEWEST") String sort,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        var result = query.list(me.id(), tab, q.trim(), sort, page, size);
        return responses.page(result.page(), java.util.Map.of("counts", result.counts()));
    }

    @Operation(summary = "UC-LOG-01 — Chi tiết đơn của shop")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<com.fasterxml.jackson.databind.JsonNode>> detail(@CurrentUser AuthUser me,
            @PathVariable long id) {
        return responses.ok(query.detail(me.id(), id));
    }

    private final com.genie.order.order.application.SellerShipments shipments;

    @Operation(summary = "UC-LOG-15 — Báo giá các hãng")
    @GetMapping("/{id}/shipping-quotes")
    public ResponseEntity<?> quotes(@CurrentUser AuthUser me,@PathVariable long id) {
        return responses.ok(shipments.quotes(me.id(),id));
    }

    @Operation(summary = "UC-LOG-02 — In phiếu gửi hàng")
    @GetMapping(value="/{id}/shipping-label", produces="application/pdf")
    public ResponseEntity<byte[]> label(@CurrentUser AuthUser me,@PathVariable long id) {
        return ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore())
                .body(shipments.label(me.id(),id));
    }

    public record Handover(String carrier) {}

    @Operation(summary = "UC-LOG-02 — Tạo vận đơn và bàn giao")
    @PostMapping("/{id}/shipments")
    public ResponseEntity<?> handover(@CurrentUser AuthUser me,@PathVariable long id,
            @RequestHeader(value="Idempotency-Key",required=false) String key,
            @RequestBody(required=false) Handover body, ClientInfo client) {
        return responses.created(shipments.create(me.id(),id,body==null ? null : body.carrier(),key,client));
    }

    public record Rejection(@jakarta.validation.constraints.NotNull OrderLifecycleService.Reason reasonCode,
                            @jakarta.validation.constraints.Size(max = 500) String note) {}

    @Operation(summary = "UC-LOG-16 — Shop từ chối đơn hàng")
    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<Void>> reject(@CurrentUser AuthUser me, @PathVariable long id,
            @jakarta.validation.Valid @RequestBody Rejection body, ClientInfo client) {
        lifecycle.reject(me.id(), id, body.reasonCode(), body.note(), client);
        return responses.ok(null);
    }

    @Operation(summary = "UC-LOG-01 — Shop bắt đầu chuẩn bị hàng")
    @PostMapping("/{id}/prepare")
    public ResponseEntity<ApiResponse<Void>> prepare(@CurrentUser AuthUser me, @PathVariable long id, ClientInfo client) {
        lifecycle.prepare(me.id(), id, client);
        return responses.ok(null);
    }
}
