// Webhook SePay (UC-PAY-03 nhánh VietQR; API 12.1; plan C3 E06.02) — công khai, xác thực bằng header Apikey
package com.genie.payment.sepay.api;

import com.genie.payment.sepay.application.SepayWebhookService;
import io.swagger.v3.oas.annotations.Operation;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments/sepay")
public class SepayWebhookController {

    private final SepayWebhookService service;

    public SepayWebhookController(SepayWebhookService service) {
        this.service = service;
    }

    @Operation(summary = "UC-PAY-03 — Webhook SePay (biến động tài khoản ngân hàng của sàn)",
            description = "Header Authorization: Apikey {SEPAY_API_KEY} (sai → 401). Ghi bank_transactions trước rồi khớp "
                    + "TRRF / TRWD / TR{id}; trùng id → bỏ qua. Luôn 200 {\"success\": true} khi đã nhận.")
    @PostMapping("/webhook")
    public ResponseEntity<Map<String, Object>> webhook(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false)
                                                       String authorization, @RequestBody String body) {
        SepayWebhookService.Outcome o = service.receive(authorization, body);
        if (!o.authorized()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("success", false));
        }
        return ResponseEntity.ok(Map.of("success", true));
    }
}
