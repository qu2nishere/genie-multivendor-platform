// Giả lập SePay báo biến động tài khoản (SEPAY_MODE=stub; plan C3 D3, E06) — đi qua ĐÚNG webhook thật
package com.genie.payment.sepay.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.payment.sepay.application.SepayWebhookService;
import com.genie.payment.vnpay.application.PaymentProperties;
import io.swagger.v3.oas.annotations.Hidden;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code POST /api/v1/dev/payments/sepay/transfers {"content":"TR123","amount":1190750,"transfer_type":"in"}} — dựng body
 * đúng định dạng SePay + Apikey đã cấu hình rồi gọi chính service của webhook. Chỉ có khi {@code genie.payment.sepay.mode=stub}.
 */
@Hidden
@RestController
@RequestMapping("/api/v1/dev/payments/sepay")
@ConditionalOnProperty(name = "genie.payment.sepay.mode", havingValue = "stub")
public class DevSepayController {

    /** Chuyển khoản giả lập (snake_case như API). {@code sepay_id} để trống → ngẫu nhiên (gửi lại cùng id = webhook trùng). */
    public record Transfer(String content, long amount, String transferType, Long sepayId) {
    }

    private final SepayWebhookService service;
    private final PaymentProperties props;
    private final ObjectMapper json;
    private final Clock clock;

    public DevSepayController(SepayWebhookService service, PaymentProperties props, ObjectMapper json, Clock clock) {
        this.service = service;
        this.props = props;
        this.json = json;
        this.clock = clock;
    }

    @PostMapping("/transfers")
    public ResponseEntity<SepayWebhookService.Outcome> transfer(@RequestBody Transfer t) throws Exception {
        long id = t.sepayId() != null ? t.sepayId() : ThreadLocalRandom.current().nextLong(1_000_000L, 9_000_000_000L);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", id);
        body.put("gateway", props.sepay().bankName());
        body.put("transactionDate", OffsetDateTime.now(clock).atZoneSameInstant(ZoneId.of("Asia/Ho_Chi_Minh"))
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        body.put("accountNumber", props.sepay().accountNumber());
        body.put("code", null);
        body.put("content", t.content());
        body.put("transferType", t.transferType() == null ? "in" : t.transferType());
        body.put("transferAmount", t.amount());
        body.put("accumulated", 0);
        body.put("subAccount", null);
        body.put("referenceCode", "FT" + id);
        body.put("description", "BankAPINotify " + t.content());
        return ResponseEntity.ok(service.receive("Apikey " + props.sepay().apiKey(), json.writeValueAsString(body)));
    }
}
