// Trang giả lập cổng VNPay cho máy dev / test (VNPAY_MODE=stub; plan C3 D3, E05.07) — đi qua ĐÚNG đường IPN + Return thật
package com.genie.payment.vnpay.api;

import com.genie.payment.vnpay.application.PaymentProperties;
import com.genie.payment.vnpay.application.VnpayIpnService;
import com.genie.payment.vnpay.application.VnpaySignature;
import com.genie.payment.vnpay.application.VnpayUrlBuilder;
import io.swagger.v3.oas.annotations.Hidden;
import java.net.URI;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

/**
 * {@code GET /api/v1/dev/payments/vnpay/pay?…} nhận đúng tham số + chữ ký mà cổng thật nhận, kiểm chữ ký như VNPay, hiện
 * trang "Thanh toán / Hủy". Bấm nút → backend dựng tham số phản hồi có chữ ký như VNPay, gọi IPN (server → server) rồi
 * chuyển trình duyệt về Return URL — cùng code với cổng thật. Chỉ có bean khi {@code genie.payment.vnpay.mode=stub}.
 */
@Hidden
@RestController
@RequestMapping("/api/v1/dev/payments/vnpay")
@ConditionalOnProperty(name = "genie.payment.vnpay.mode", havingValue = "stub")
public class DevVnpayGatewayController {

    private static final Logger log = LoggerFactory.getLogger(DevVnpayGatewayController.class);

    private final PaymentProperties props;
    private final VnpayIpnService ipn;
    private final Clock clock;

    public DevVnpayGatewayController(PaymentProperties props, VnpayIpnService ipn, Clock clock) {
        this.props = props;
        this.ipn = ipn;
        this.clock = clock;
        log.warn("VNPAY_MODE=stub — đang bật trang giả lập VNPay /api/v1/dev/payments/vnpay (không dùng cho production)");
    }

    @GetMapping(value = "/pay", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> pay(@RequestParam Map<String, String> params) {
        if (!VnpaySignature.verify(params, props.vnpay().hashSecret())) {
            return ResponseEntity.badRequest().contentType(MediaType.TEXT_HTML)
                    .body(page("Sai chữ ký", "<p>Chữ ký vnp_SecureHash không hợp lệ (mã lỗi 97).</p>"));
        }
        String ref = HtmlUtils.htmlEscape(params.getOrDefault("vnp_TxnRef", ""));
        long amount = Long.parseLong(params.getOrDefault("vnp_Amount", "0")) / 100;
        String info = HtmlUtils.htmlEscape(params.getOrDefault("vnp_OrderInfo", ""));
        String form = "<form method=\"post\" action=\"complete\" style=\"display:inline\">"
                + "<input type=\"hidden\" name=\"txn_ref\" value=\"" + ref + "\">"
                + "<input type=\"hidden\" name=\"amount\" value=\"" + amount + "\">"
                + "<input type=\"hidden\" name=\"order_info\" value=\"" + info + "\">"
                + "<button name=\"result\" value=\"success\" id=\"pay-success\">Thanh toán thành công</button> "
                + "<button name=\"result\" value=\"cancel\" id=\"pay-cancel\">Hủy giao dịch</button></form>";
        String body = "<p>Mã giao dịch: <b id=\"txn-ref\">" + ref + "</b></p><p>Số tiền: <b id=\"amount\">"
                + String.format("%,d", amount).replace(',', '.') + "₫</b></p><p>" + info + "</p>" + form;
        return ResponseEntity.ok().contentType(MediaType.TEXT_HTML).body(page("Cổng VNPay giả lập", body));
    }

    @PostMapping("/complete")
    public ResponseEntity<Void> complete(@RequestParam("txn_ref") String txnRef, @RequestParam long amount,
                                         @RequestParam(value = "order_info", required = false) String orderInfo,
                                         @RequestParam String result) {
        Map<String, String> p = callbackParams(txnRef, amount, orderInfo, "success".equals(result));
        ipn.handleIpn(withHash(p));   // VNPay gọi IPN server → server trước khi đưa trình duyệt về
        String query = VnpaySignature.signedQuery(p, props.vnpay().hashSecret());
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(props.vnpay().returnUrl() + "?" + query)).build();
    }

    /** Tham số phản hồi như VNPay: 00/00 thành công, 24/02 khách hủy. */
    public Map<String, String> callbackParams(String txnRef, long amount, String orderInfo, boolean ok) {
        Map<String, String> p = new LinkedHashMap<>();
        p.put("vnp_Amount", String.valueOf(amount * 100));
        p.put("vnp_BankCode", "NCB");
        p.put("vnp_BankTranNo", "VNP" + ThreadLocalRandom.current().nextInt(10_000_000, 99_999_999));
        p.put("vnp_CardType", "ATM");
        p.put("vnp_OrderInfo", orderInfo == null ? "Thanh toan" : orderInfo);
        p.put("vnp_PayDate", OffsetDateTime.now(clock).atZoneSameInstant(VnpayUrlBuilder.VN).format(VnpayUrlBuilder.VNP_TIME));
        p.put("vnp_ResponseCode", ok ? "00" : "24");
        p.put("vnp_TmnCode", props.vnpay().tmnCode());
        p.put("vnp_TransactionNo", String.valueOf(ThreadLocalRandom.current().nextInt(10_000_000, 99_999_999)));
        p.put("vnp_TransactionStatus", ok ? "00" : "02");
        p.put("vnp_TxnRef", txnRef);
        return p;
    }

    private Map<String, String> withHash(Map<String, String> p) {
        Map<String, String> m = new LinkedHashMap<>(p);
        m.put(VnpaySignature.SECURE_HASH, VnpaySignature.sign(p, props.vnpay().hashSecret()));
        return m;
    }

    private static String page(String title, String body) {
        return "<!doctype html><html lang=\"vi\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" "
                + "content=\"width=device-width,initial-scale=1\"><title>" + title + "</title><style>body{font-family:system-ui,"
                + "sans-serif;max-width:420px;margin:48px auto;padding:0 16px}button{padding:10px 16px;margin-top:12px;"
                + "font-size:15px;cursor:pointer}#pay-success{background:#0a7d3b;color:#fff;border:0;border-radius:6px}"
                + "#pay-cancel{background:#fff;border:1px solid #999;border-radius:6px}</style></head><body><h1>" + title
                + "</h1><p style=\"color:#a15c00\">Chế độ giả lập (VNPAY_MODE=stub) — không trừ tiền thật.</p>" + body
                + "</body></html>";
    }
}
