// IPN + Return URL của VNPay (UC-PAY-03; API 12.1; plan C3 E05.04) — công khai, xác thực bằng chữ ký HMAC-SHA512
package com.genie.payment.vnpay.api;

import com.genie.payment.vnpay.application.VnpayIpnService;
import com.genie.payment.vnpay.application.VnpayIpnService.IpnResponse;
import io.swagger.v3.oas.annotations.Operation;
import java.net.URI;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments/vnpay")
public class VnpayController {

    private final VnpayIpnService service;

    public VnpayController(VnpayIpnService service) {
        this.service = service;
    }

    @Operation(summary = "UC-PAY-03 — IPN VNPay (server → server)",
            description = "Chữ ký HMAC-SHA512 (vnp_SecureHash). Trả đúng định dạng VNPay: 00 xác nhận, 01 không có giao dịch, "
                    + "02 đã xử lý, 04 sai số tiền, 97 sai chữ ký, 99 lỗi (VNPay gửi lại). Idempotent.")
    @GetMapping("/ipn")
    public ResponseEntity<IpnResponse> ipn(@RequestParam Map<String, String> params) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.handleIpn(params));
    }

    @Operation(summary = "UC-PAY-03 — Return URL VNPay (trình duyệt)",
            description = "Chỉ kiểm chữ ký rồi 302 về return_url của giao dịch (?session=&session_id=&result=success|failed|"
                    + "invalid). Không đổi trạng thái — trạng thái thật lấy từ IPN.")
    @GetMapping("/return")
    public ResponseEntity<Void> returnUrl(@RequestParam Map<String, String> params) {
        VnpayIpnService.ReturnTarget t = service.handleReturn(params);
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(t.location()))
                .cacheControl(CacheControl.noStore()).build();
    }
}
