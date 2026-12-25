// Dựng URL thanh toán VNPay 2.1.0 (UC-PAY-01 b2; plan C3 D3, E05.01)
package com.genie.payment.vnpay.application;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * {@code vnp_Amount = số tiền × 100}, {@code vnp_TxnRef = TR{id}}, ngày giờ theo giờ Việt Nam {@code yyyyMMddHHmmss},
 * {@code vnp_ExpireDate} = hạn giữ chỗ của phiên. {@code vnp_OrderInfo} không dấu (VNPay yêu cầu). Chế độ stub: cùng tham số
 * + chữ ký nhưng trỏ tới trang giả lập của backend ({@code /api/v1/dev/payments/vnpay/pay}).
 */
@Component
public class VnpayUrlBuilder {

    public static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    public static final DateTimeFormatter VNP_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    public static final String DEV_GATEWAY_PATH = "/api/v1/dev/payments/vnpay/pay";

    private final PaymentProperties props;

    public VnpayUrlBuilder(PaymentProperties props) {
        this.props = props;
    }

    public Map<String, String> params(String txnRef, long amount, String sessionCode, OffsetDateTime createdAt,
                                      OffsetDateTime expiresAt, String clientIp) {
        Map<String, String> p = new LinkedHashMap<>();
        p.put("vnp_Version", "2.1.0");
        p.put("vnp_Command", "pay");
        p.put("vnp_TmnCode", props.vnpay().tmnCode());
        p.put("vnp_Amount", String.valueOf(Math.multiplyExact(amount, 100L)));
        p.put("vnp_CurrCode", "VND");
        p.put("vnp_TxnRef", txnRef);
        p.put("vnp_OrderInfo", "Thanh toan don hang " + sessionCode + " ma " + txnRef);
        p.put("vnp_OrderType", "other");
        p.put("vnp_Locale", "vn");
        p.put("vnp_ReturnUrl", props.vnpay().returnUrl());
        p.put("vnp_IpAddr", clientIp == null || clientIp.isBlank() ? "127.0.0.1" : clientIp);
        p.put("vnp_CreateDate", createdAt.atZoneSameInstant(VN).format(VNP_TIME));
        p.put("vnp_ExpireDate", expiresAt.atZoneSameInstant(VN).format(VNP_TIME));
        return p;
    }

    public String url(Map<String, String> params) {
        String base = props.vnpay().stub() ? trimSlash(props.apiBaseUrl()) + DEV_GATEWAY_PATH : props.vnpay().payUrl();
        return base + "?" + VnpaySignature.signedQuery(params, props.vnpay().hashSecret());
    }

    private static String trimSlash(String s) {
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }
}
