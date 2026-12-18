// Chữ ký API hoàn tiền / truy vấn của VNPay (UC-SUP-04; plan C8 D10, U05.01) — KHÁC chữ ký lúc thanh toán
package com.genie.payment.vnpay.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;

/**
 * API {@code merchant_webapi/api/transaction} băm HMAC-SHA512 chuỗi các giá trị nối bằng {@code |} theo <b>thứ tự cố định</b>
 * (không sắp theo tên, không URL-encode như lúc thanh toán). Thiếu trường → chuỗi rỗng ở vị trí đó.
 */
public final class VnpayRefundSignature {

    /** Thứ tự trường của lệnh hoàn ({@code vnp_Command = refund}). */
    static final List<String> REFUND_FIELDS = List.of("vnp_RequestId", "vnp_Version", "vnp_Command", "vnp_TmnCode",
            "vnp_TransactionType", "vnp_TxnRef", "vnp_Amount", "vnp_TransactionNo", "vnp_TransactionDate",
            "vnp_CreateBy", "vnp_CreateDate", "vnp_IpAddr", "vnp_OrderInfo");

    /** Thứ tự trường của lệnh truy vấn ({@code vnp_Command = querydr}). */
    static final List<String> QUERY_FIELDS = List.of("vnp_RequestId", "vnp_Version", "vnp_Command", "vnp_TmnCode",
            "vnp_TxnRef", "vnp_TransactionDate", "vnp_CreateDate", "vnp_IpAddr", "vnp_OrderInfo");

    /** Thứ tự trường của phản hồi lệnh hoàn. */
    static final List<String> REFUND_RESPONSE_FIELDS = List.of("vnp_ResponseId", "vnp_Command", "vnp_ResponseCode",
            "vnp_Message", "vnp_TmnCode", "vnp_TxnRef", "vnp_Amount", "vnp_BankCode", "vnp_PayDate",
            "vnp_TransactionNo", "vnp_TransactionType", "vnp_TransactionStatus", "vnp_OrderInfo");

    /** Thứ tự trường của phản hồi lệnh truy vấn. */
    static final List<String> QUERY_RESPONSE_FIELDS = List.of("vnp_ResponseId", "vnp_Command", "vnp_ResponseCode",
            "vnp_Message", "vnp_TmnCode", "vnp_TxnRef", "vnp_Amount", "vnp_BankCode", "vnp_PayDate",
            "vnp_TransactionNo", "vnp_TransactionType", "vnp_TransactionStatus", "vnp_OrderInfo", "vnp_PromotionCode",
            "vnp_PromotionAmount");

    private VnpayRefundSignature() {
    }

    public static String data(List<String> fields, Map<String, String> values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) {
                sb.append('|');
            }
            String v = values.get(fields.get(i));
            sb.append(v == null ? "" : v);
        }
        return sb.toString();
    }

    public static String sign(List<String> fields, Map<String, String> values, String secret) {
        return VnpaySignature.hmacSha512(secret, data(fields, values));
    }

    /** Chữ ký phản hồi khớp (không có chữ ký / thiếu khóa → {@code false}). */
    public static boolean verify(List<String> fields, Map<String, String> response, String secret) {
        String received = response.get(VnpaySignature.SECURE_HASH);
        if (received == null || received.isBlank() || secret == null || secret.isBlank()) {
            return false;
        }
        String expected = sign(fields, response, secret);
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.US_ASCII),
                received.toLowerCase().getBytes(StandardCharsets.US_ASCII));
    }
}
