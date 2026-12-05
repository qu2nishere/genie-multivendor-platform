package com.genie.payment.vnpay.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

/** Chữ ký API hoàn tiền VNPay: nối giá trị bằng "|" theo thứ tự cố định, HMAC-SHA512 (plan C8 D10, U05.05). */
class VnpayRefundSignatureTest {

    static String hmac(String secret, String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA512");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
        return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
    }

    static Map<String, String> refund() {
        Map<String, String> p = new LinkedHashMap<>();
        p.put("vnp_OrderInfo", "Hoan tien TRRF12");   // thứ tự đưa vào không quan trọng
        p.put("vnp_RequestId", "RF1-abc");
        p.put("vnp_Version", "2.1.0");
        p.put("vnp_Command", "refund");
        p.put("vnp_TmnCode", "TESTTMN");
        p.put("vnp_TransactionType", "03");
        p.put("vnp_TxnRef", "TR77");
        p.put("vnp_Amount", "15000000");
        p.put("vnp_TransactionNo", "14000123");
        p.put("vnp_TransactionDate", "20260608140000");
        p.put("vnp_CreateBy", "genie-system");
        p.put("vnp_CreateDate", "20260610090000");
        p.put("vnp_IpAddr", "127.0.0.1");
        return p;
    }

    @Test
    void refundDataFollowsTheDocumentedFieldOrder() {
        assertThat(VnpayRefundSignature.data(VnpayRefundSignature.REFUND_FIELDS, refund())).isEqualTo(
                "RF1-abc|2.1.0|refund|TESTTMN|03|TR77|15000000|14000123|20260608140000|genie-system|20260610090000"
                        + "|127.0.0.1|Hoan tien TRRF12");
    }

    @Test
    void signatureIsHmacSha512OfThePipeJoinedData() throws Exception {
        String data = VnpayRefundSignature.data(VnpayRefundSignature.REFUND_FIELDS, refund());
        assertThat(VnpayRefundSignature.sign(VnpayRefundSignature.REFUND_FIELDS, refund(), "secret"))
                .isEqualTo(hmac("secret", data));
    }

    @Test
    void responseSignatureIsVerifiedAndTamperingIsDetected() throws Exception {
        Map<String, String> r = new LinkedHashMap<>();
        r.put("vnp_ResponseId", "R1");
        r.put("vnp_Command", "refund");
        r.put("vnp_ResponseCode", "00");
        r.put("vnp_Message", "Refund success");
        r.put("vnp_TmnCode", "TESTTMN");
        r.put("vnp_TxnRef", "TR77");
        r.put("vnp_Amount", "15000000");
        r.put("vnp_TransactionNo", "14000999");
        r.put("vnp_TransactionType", "03");
        r.put("vnp_TransactionStatus", "05");
        r.put("vnp_SecureHash", hmac("secret", VnpayRefundSignature.data(
                VnpayRefundSignature.REFUND_RESPONSE_FIELDS, r)));
        assertThat(VnpayRefundSignature.verify(VnpayRefundSignature.REFUND_RESPONSE_FIELDS, r, "secret")).isTrue();
        r.put("vnp_Amount", "99000000");
        assertThat(VnpayRefundSignature.verify(VnpayRefundSignature.REFUND_RESPONSE_FIELDS, r, "secret")).isFalse();
        assertThat(VnpayRefundSignature.verify(VnpayRefundSignature.REFUND_RESPONSE_FIELDS, r, "")).isFalse();
    }
}
