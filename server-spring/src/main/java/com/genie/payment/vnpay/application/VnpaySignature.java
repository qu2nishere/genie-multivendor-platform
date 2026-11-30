// Chữ ký HMAC-SHA512 của VNPay 2.1.0 (UC-PAY-01 b2, UC-PAY-03 b2–4; plan C3 E05.01)
package com.genie.payment.vnpay.application;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Theo mã mẫu chính thức của VNPay (Java, API 2.1.0): sắp tham số {@code vnp_*} theo tên (ASCII), bỏ giá trị rỗng, ghép
 * {@code key=URLEncode(value, US_ASCII)} bằng {@code &} (khoảng trắng → {@code +}) làm chuỗi băm; băm HMAC-SHA512 với
 * {@code vnp_HashSecret}, hex. Khi kiểm IPN / Return bỏ {@code vnp_SecureHash} và {@code vnp_SecureHashType}.
 */
public final class VnpaySignature {

    public static final String SECURE_HASH = "vnp_SecureHash";
    public static final String SECURE_HASH_TYPE = "vnp_SecureHashType";

    private VnpaySignature() {
    }

    /** Chuỗi băm (cũng là query string không kèm chữ ký). */
    public static String hashData(Map<String, String> params) {
        StringJoiner j = new StringJoiner("&");
        new TreeMap<>(params).forEach((k, v) -> {
            if (v == null || v.isEmpty() || SECURE_HASH.equals(k) || SECURE_HASH_TYPE.equals(k)) {
                return;
            }
            j.add(encode(k) + "=" + encode(v));
        });
        return j.toString();
    }

    public static String sign(Map<String, String> params, String secret) {
        return hmacSha512(secret, hashData(params));
    }

    /** Query string đầy đủ để chuyển hướng tới cổng (đã kèm {@code vnp_SecureHash}). */
    public static String signedQuery(Map<String, String> params, String secret) {
        String data = hashData(params);
        return data + "&" + SECURE_HASH + "=" + hmacSha512(secret, data);
    }

    /** Chữ ký gửi về khớp (so sánh hằng thời gian, không phân biệt hoa thường). */
    public static boolean verify(Map<String, String> params, String secret) {
        String received = params.get(SECURE_HASH);
        if (received == null || received.isBlank() || secret == null || secret.isBlank()) {
            return false;
        }
        String expected = sign(params, secret);
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.US_ASCII),
                received.toLowerCase().getBytes(StandardCharsets.US_ASCII));
    }

    static String hmacSha512(String secret, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            byte[] raw = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(raw.length * 2);
            for (byte b : raw) {
                sb.append(String.format("%02x", b & 0xff));
            }
            return sb.toString();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String encode(String v) {
        return URLEncoder.encode(v, StandardCharsets.US_ASCII);
    }
}
