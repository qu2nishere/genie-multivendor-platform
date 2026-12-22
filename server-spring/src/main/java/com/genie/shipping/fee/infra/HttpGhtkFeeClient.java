package com.genie.shipping.fee.infra;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.shipping.fee.application.GhtkFeeClient;
import com.genie.shipping.fee.application.Parcel;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Phí GHTK thật theo địa giới 2 cấp — gọi {@code GET /services/shipment/fee} (chỉ xem phí, KHÔNG tạo đơn) với tên
 * tỉnh / phường dạng chuỗi ({@code pick_province}, {@code pick_ward}, {@code province}, {@code ward}), header
 * {@code Token} (và {@code X-Client-Source} nếu có). Timeout 3 giây, lỗi mạng / 5xx → quoter chuyển bảng dự phòng. Bật
 * bằng {@code GHTK_MODE=http}; địa chỉ API {@code GHTK_API_URL}.
 */
@Component
@ConditionalOnProperty(name = "GHTK_MODE", havingValue = "http")
public class HttpGhtkFeeClient implements GhtkFeeClient {

    private static final Logger log = LoggerFactory.getLogger(HttpGhtkFeeClient.class);
    static final String DEFAULT_GHTK_API = "https://services.giaohangtietkiem.vn";
    /** GHTK giới hạn khai giá tối đa 20 triệu cho kiện tiêu chuẩn. */
    static final long MAX_VALUE = 20_000_000L;
    private static final ObjectMapper JSON = new ObjectMapper();

    private final RestClient http;
    private final String token;
    private final String clientSource;

    @Autowired
    public HttpGhtkFeeClient(@Value("${genie.shipping.ghtk-token:}") String token,
                             @Value("${GHTK_API_URL:" + DEFAULT_GHTK_API + "}") String baseUrl,
                             @Value("${GHTK_CLIENT_SOURCE:}") String clientSource,
                             RestClient.Builder builder) {
        this(builder.requestFactory(timeouts()).baseUrl(baseUrl).build(), token, clientSource);
        log.info("Phí vận chuyển: gọi GHTK {} /services/shipment/fee (GHTK_MODE=http).", baseUrl);
    }

    HttpGhtkFeeClient(RestClient http, String token, String clientSource) {
        this.http = http;
        this.token = token == null ? "" : token.trim();
        this.clientSource = clientSource == null ? "" : clientSource.trim();
    }

    private static SimpleClientHttpRequestFactory timeouts() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3_000);
        factory.setReadTimeout(3_000);
        return factory;
    }

    @Override
    public long fee(Parcel p) {
        if (token.isEmpty()) {
            throw new IllegalStateException("Thiếu GHTK_TOKEN khi GHTK_MODE=http");
        }
        RestClient.RequestHeadersSpec<?> req = http.get().uri(uriBuilder -> {
            uriBuilder.path("/services/shipment/fee")
                    .queryParam("pick_province", p.fromProvince())
                    .queryParam("province", p.toProvince())
                    .queryParam("weight", Math.max(1, p.weightGrams()))
                    .queryParam("value", Math.min(Math.max(0L, p.subtotal()), MAX_VALUE));
            if (p.fromDistrict() != null && !p.fromDistrict().isBlank()) {
                uriBuilder.queryParam("pick_district", p.fromDistrict());
            }
            if (p.fromWard() != null && !p.fromWard().isBlank()) {
                uriBuilder.queryParam("pick_ward", p.fromWard());
            }
            if (p.toWard() != null && !p.toWard().isBlank()) {
                uriBuilder.queryParam("ward", p.toWard());
            }
            return uriBuilder.build();
        }).header("Token", token);

        if (!clientSource.isEmpty()) {
            req = req.header("X-Client-Source", clientSource);
        }

        String raw = req.retrieve().body(String.class);
        return total(parse(raw));
    }

    private static Map<?, ?> parse(String raw) {
        try {
            return raw == null || raw.isBlank() ? null : JSON.readValue(raw, Map.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("GHTK trả nội dung không phải JSON", e);
        }
    }

    /** {@code success == true} và {@code fee.fee} (VND, đã gồm cước chính + phụ phí + bảo hiểm). */
    private static long total(Map<?, ?> res) {
        if (res == null || !Boolean.TRUE.equals(res.get("success")) || !(res.get("fee") instanceof Map<?, ?> fee)) {
            throw new IllegalStateException("GHTK trả kết quả phí không hợp lệ: " + res);
        }
        if (fee.get("fee") instanceof Number total && total.longValue() >= 0) {
            return total.longValue();
        }
        throw new IllegalStateException("GHTK không trả phí: " + res);
    }
}
