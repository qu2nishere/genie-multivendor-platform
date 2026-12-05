// Webhook hành trình của hãng (UC-LOG-03; API 12.1; plan C4 D11) — không JWT, xác thực bằng secret trên đường dẫn
package com.genie.shipping.shipment.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.genie.shipping.shipment.application.CarrierWebhookService;
import com.genie.shipping.shipment.domain.CarrierType;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class CarrierWebhookController {

    private final CarrierWebhookService service;

    /** Payload GHN (các hãng giả lập dùng cùng dạng). Trường thừa bị bỏ qua. */
    public record Update(@JsonProperty("OrderCode") @NotBlank @Size(max = 80) String tracking,
                         @JsonProperty("Status") @NotBlank @Size(max = 100) String status,
                         @JsonProperty("Time") @NotNull OffsetDateTime time,
                         @JsonProperty("Warehouse") @Size(max = 255) String location,
                         @JsonProperty("Reason") @Size(max = 500) String reason) {
    }

    @Operation(summary = "UC-LOG-03 — Cập nhật hành trình từ hãng vận chuyển")
    @PostMapping("/api/v1/shipping/{carrier}/webhook/{secret}")
    public void receive(@PathVariable String carrier, @PathVariable String secret, @RequestBody @Valid Update update) {
        CarrierType type = service.authenticate(carrier, secret);
        service.apply(type, update.tracking(), update.status(), update.time(), update.location(), update.reason());
    }
}
