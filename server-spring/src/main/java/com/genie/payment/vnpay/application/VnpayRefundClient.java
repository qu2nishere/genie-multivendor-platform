// Gọi API hoàn tiền / truy vấn VNPay — VNPAY_MODE=stub giả lập thành công (UC-SUP-04; plan C8 D10, U05.01)
package com.genie.payment.vnpay.application;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Tài liệu VNPay "API truy vấn / hoàn tiền" ({@code POST merchant_webapi/api/transaction}, JSON): chữ ký nối {@code |} theo
 * {@link VnpayRefundSignature}; thành công khi {@code vnp_ResponseCode = 00}. Truy vấn ({@code querydr}) coi hoàn xong khi
 * {@code vnp_TransactionType ∈ {02, 03}} và {@code vnp_TransactionStatus = 00}; {@code 05 / 06} = VNPay / ngân hàng đang xử lý.
 */
@Component
public class VnpayRefundClient implements VnpayRefundGateway {

    private static final Logger log = LoggerFactory.getLogger(VnpayRefundClient.class);

    private final PaymentProperties props;
    private final ObjectMapper json;
    private final Clock clock;
    private final RestClient http;

    public VnpayRefundClient(PaymentProperties props, ObjectMapper json, Clock clock, RestClient.Builder builder) {
        this.props = props;
        this.json = json;
        this.clock = clock;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) Duration.ofSeconds(5).toMillis());
        factory.setReadTimeout((int) Duration.ofSeconds(20).toMillis());
        this.http = builder.requestFactory(factory).build();
    }

    @Override
    public Outcome refund(RefundCall c) {
        if (props.vnpay().stub()) {
            return Outcome.success("STUB-RF-" + c.requestId());
        }
        Map<String, String> p = new LinkedHashMap<>();
        p.put("vnp_RequestId", c.requestId());
        p.put("vnp_Version", "2.1.0");
        p.put("vnp_Command", "refund");
        p.put("vnp_TmnCode", props.vnpay().tmnCode());
        p.put("vnp_TransactionType", c.full() ? "02" : "03");
        p.put("vnp_TxnRef", c.txnRef());
        p.put("vnp_Amount", String.valueOf(Math.multiplyExact(c.amount(), 100L)));
        p.put("vnp_TransactionNo", c.transactionNo());
        p.put("vnp_TransactionDate", c.transactionDate());
        p.put("vnp_CreateBy", c.createdBy());
        p.put("vnp_CreateDate", now());
        p.put("vnp_IpAddr", ip(c.ipAddr()));
        p.put("vnp_OrderInfo", c.orderInfo());
        p.put(VnpaySignature.SECURE_HASH,
                VnpayRefundSignature.sign(VnpayRefundSignature.REFUND_FIELDS, p, props.vnpay().hashSecret()));
        Map<String, String> r = post(p);
        if (r == null) {
            return Outcome.failed("NETWORK", "Không gọi được VNPay");
        }
        if (unsignedError(r)) {
            return unsigned(r, c.txnRef());
        }
        if (!VnpayRefundSignature.verify(VnpayRefundSignature.REFUND_RESPONSE_FIELDS, r, props.vnpay().hashSecret())) {
            log.warn("Phản hồi hoàn tiền VNPay sai chữ ký — TxnRef {} RequestId {}", c.txnRef(), c.requestId());
            return Outcome.failed("97", "Phản hồi VNPay sai chữ ký");
        }
        String code = r.get("vnp_ResponseCode");
        if ("00".equals(code)) {
            return Outcome.success(firstNonBlank(r.get("vnp_TransactionNo"), r.get("vnp_ResponseId")));
        }
        return Outcome.failed(code, r.get("vnp_Message"));
    }

    @Override
    public Outcome query(QueryCall c) {
        if (props.vnpay().stub()) {
            return Outcome.success("STUB-RF-" + c.requestId());
        }
        Map<String, String> p = new LinkedHashMap<>();
        p.put("vnp_RequestId", c.requestId());
        p.put("vnp_Version", "2.1.0");
        p.put("vnp_Command", "querydr");
        p.put("vnp_TmnCode", props.vnpay().tmnCode());
        p.put("vnp_TxnRef", c.txnRef());
        p.put("vnp_TransactionDate", c.transactionDate());
        p.put("vnp_CreateDate", now());
        p.put("vnp_IpAddr", ip(c.ipAddr()));
        p.put("vnp_OrderInfo", c.orderInfo());
        p.put(VnpaySignature.SECURE_HASH,
                VnpayRefundSignature.sign(VnpayRefundSignature.QUERY_FIELDS, p, props.vnpay().hashSecret()));
        Map<String, String> r = post(p);
        if (r == null) {
            return Outcome.failed("NETWORK", "Không gọi được VNPay");
        }
        if (unsignedError(r)) {
            return unsigned(r, c.txnRef());
        }
        if (!VnpayRefundSignature.verify(VnpayRefundSignature.QUERY_RESPONSE_FIELDS, r, props.vnpay().hashSecret())) {
            return Outcome.failed("97", "Phản hồi VNPay sai chữ ký");
        }
        String type = r.get("vnp_TransactionType");
        String status = r.get("vnp_TransactionStatus");
        if (!"00".equals(r.get("vnp_ResponseCode"))) {
            return Outcome.failed(r.get("vnp_ResponseCode"), r.get("vnp_Message"));
        }
        if (("02".equals(type) || "03".equals(type)) && "00".equals(status)) {
            return Outcome.success(r.get("vnp_TransactionNo"));
        }
        if ("05".equals(status) || "06".equals(status)) {
            return Outcome.pending(status, "VNPay / ngân hàng đang xử lý hoàn tiền");
        }
        return Outcome.failed(status, r.get("vnp_Message"));
    }

    /** VNPay báo lỗi hệ thống bằng một thân chỉ có mã và câu báo, không ký (sandbox trả {@code 99} cho mọi lệnh hoàn, tra cứu). */
    private static boolean unsignedError(Map<String, String> r) {
        String hash = r.get(VnpaySignature.SECURE_HASH);
        return (hash == null || hash.isBlank()) && !"00".equals(r.get("vnp_ResponseCode"));
    }

    /**
     * Ghi nguyên mã và câu báo cho nhân viên đọc, nhưng giữ mã {@code ERROR}: không có chữ ký thì không kết luận được VNPay đã
     * hoàn hay chưa, nên không mở đường chuyển khoản tay (tránh trả khách hai lần).
     */
    private static Outcome unsigned(Map<String, String> r, String txnRef) {
        log.warn("VNPay báo lỗi không kèm chữ ký — TxnRef {}: {} {}", txnRef, r.get("vnp_ResponseCode"), r.get("vnp_Message"));
        return Outcome.failed("ERROR", "VNPay báo lỗi " + r.get("vnp_ResponseCode") + ": " + r.get("vnp_Message"));
    }

    private Map<String, String> post(Map<String, String> body) {
        try {
            String raw = http.post().uri(props.vnpay().apiUrl()).contentType(MediaType.APPLICATION_JSON)
                    .body(body).retrieve().body(String.class);
            Map<String, Object> parsed = json.readValue(raw, new TypeReference<>() {
            });
            Map<String, String> out = new LinkedHashMap<>();
            parsed.forEach((k, v) -> out.put(k, v == null ? null : String.valueOf(v)));
            return out;
        } catch (Exception e) {
            log.warn("Gọi API VNPay ({}) lỗi: {}", body.get("vnp_Command"), e.toString());
            return null;
        }
    }

    private String now() {
        return OffsetDateTime.now(clock).atZoneSameInstant(VnpayUrlBuilder.VN).format(VnpayUrlBuilder.VNP_TIME);
    }

    private static String ip(String ip) {
        return ip == null || ip.isBlank() ? "127.0.0.1" : ip;
    }

    private static String firstNonBlank(String a, String b) {
        return a != null && !a.isBlank() ? a : b;
    }
}
