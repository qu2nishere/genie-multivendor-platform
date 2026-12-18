package com.genie.payment.vnpay;

import static org.assertj.core.api.Assertions.assertThat;

import com.genie.payment.vnpay.application.VnpaySignature;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * UC-PAY-01 / 03 — chữ ký HMAC-SHA512 theo mã mẫu VNPay 2.1.0 (plan C3 E05.08). Vector kỳ vọng tính độc lập bằng Python
 * ({@code hmac.new(b"test-vnpay-secret", data, hashlib.sha512)}, {@code urllib.parse.quote_plus}).
 */
class VnpaySignatureTest {

    private static Map<String, String> sample() {
        Map<String, String> p = new HashMap<>();
        p.put("vnp_Version", "2.1.0");
        p.put("vnp_Command", "pay");
        p.put("vnp_TmnCode", "TESTTMN");
        p.put("vnp_Amount", "119075000");
        p.put("vnp_CurrCode", "VND");
        p.put("vnp_TxnRef", "TR42");
        p.put("vnp_OrderInfo", "Thanh toan don hang CS-8F21A ma TR42");
        p.put("vnp_OrderType", "other");
        p.put("vnp_Locale", "vn");
        p.put("vnp_ReturnUrl", "http://localhost:8080/api/v1/payments/vnpay/return");
        p.put("vnp_IpAddr", "127.0.0.1");
        p.put("vnp_CreateDate", "20260608142200");
        p.put("vnp_ExpireDate", "20260608143700");
        return p;
    }

    @Test
    void hashDataIsSortedAndFormEncoded() {
        assertThat(VnpaySignature.hashData(sample())).isEqualTo("vnp_Amount=119075000&vnp_Command=pay"
                + "&vnp_CreateDate=20260608142200&vnp_CurrCode=VND&vnp_ExpireDate=20260608143700&vnp_IpAddr=127.0.0.1"
                + "&vnp_Locale=vn&vnp_OrderInfo=Thanh+toan+don+hang+CS-8F21A+ma+TR42&vnp_OrderType=other"
                + "&vnp_ReturnUrl=http%3A%2F%2Flocalhost%3A8080%2Fapi%2Fv1%2Fpayments%2Fvnpay%2Freturn"
                + "&vnp_TmnCode=TESTTMN&vnp_TxnRef=TR42&vnp_Version=2.1.0");
    }

    @Test
    void signatureMatchesIndependentVector() {
        assertThat(VnpaySignature.sign(sample(), "test-vnpay-secret")).isEqualTo("5e2d687e3e5e4fcdc65c7b1e61138b348bec17d3"
                + "6ea75095e24cb539a28289a392ed85039ac23c0fff5b10882df0eb60c3aaed483036e3740f9b21ae0f859d17");
    }

    @Test
    void verifyAcceptsValidAndRejectsTamperedOrWrongSecret() {
        Map<String, String> p = sample();
        p.put(VnpaySignature.SECURE_HASH, VnpaySignature.sign(p, "test-vnpay-secret").toUpperCase());
        p.put(VnpaySignature.SECURE_HASH_TYPE, "HmacSHA512");
        assertThat(VnpaySignature.verify(p, "test-vnpay-secret")).isTrue();   // hoa / thường đều nhận
        assertThat(VnpaySignature.verify(p, "other-secret")).isFalse();
        p.put("vnp_Amount", "119075001");
        assertThat(VnpaySignature.verify(p, "test-vnpay-secret")).isFalse();
        p.remove(VnpaySignature.SECURE_HASH);
        assertThat(VnpaySignature.verify(p, "test-vnpay-secret")).isFalse();
    }

    @Test
    void emptyValuesAreSkipped() {
        Map<String, String> p = new HashMap<>(Map.of("vnp_A", "1", "vnp_B", ""));
        assertThat(VnpaySignature.hashData(p)).isEqualTo("vnp_A=1");
    }
}
