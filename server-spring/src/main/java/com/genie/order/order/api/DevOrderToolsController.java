package com.genie.order.order.api;

import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.order.order.application.AutoCompleteOrdersJob;
import com.genie.order.order.application.OverdueHandoverJob;
import com.genie.order.order.application.ReturnDecisionTimeoutJob;
import io.swagger.v3.oas.annotations.Operation;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Công cụ máy dev (chỉ profile {@code local}, cần đăng nhập): chạy ngay một lượt tự hoàn tất (UC-ORD-12) thay vì chờ tới phút 0
 * — dùng trong kịch bản chạy thật C5 (plan 2026-11-30 mục 7). Không có ở môi trường khác.
 */
@RestController
@Profile("local")
@RequestMapping("/api/v1/dev/orders")
public class DevOrderToolsController {

    private static final Logger log = LoggerFactory.getLogger(DevOrderToolsController.class);

    private final AutoCompleteOrdersJob job;
    private final ReturnDecisionTimeoutJob returnTimeout;
    private final OverdueHandoverJob handover;
    private final ApiResponseFactory responses;

    public DevOrderToolsController(AutoCompleteOrdersJob job, ReturnDecisionTimeoutJob returnTimeout,
                                   OverdueHandoverJob handover,
                                   ApiResponseFactory responses) {
        this.job = job;
        this.returnTimeout = returnTimeout;
        this.handover = handover;
        this.responses = responses;
        log.warn("Profile local — bật công cụ dev /api/v1/dev/orders (không dùng cho production)");
    }

    @Operation(summary = "DEV — Chạy ngay một lượt tự hoàn tất đơn (UC-ORD-12)")
    @PostMapping("/auto-complete")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> autoComplete() {
        return responses.ok(Map.of("completed", job.run()));
    }

    @Operation(summary = "DEV — Chạy ngay một lượt tự hoàn tiền đơn hàng hoàn về quá hạn xử lý")
    @PostMapping("/return-timeout")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> returnTimeout() {
        return responses.ok(Map.of("refunded", returnTimeout.run()));
    }

    @Operation(summary = "DEV — Chạy ngay một lượt nhắc / tự hủy đơn shop trễ bàn giao (policy 10.7)")
    @PostMapping("/handover")
    public ResponseEntity<ApiResponse<OverdueHandoverJob.Result>> handover() {
        return responses.ok(handover.run());
    }
}
