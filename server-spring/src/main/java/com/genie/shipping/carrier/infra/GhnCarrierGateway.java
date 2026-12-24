// GHN thật (plan C4 D5, D8, D14, H04.02; plan sửa C4 S01.02) — bật bằng genie.shipping.carrier-mode=http (CARRIER_MODE)
package com.genie.shipping.carrier.infra;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.shipping.carrier.application.CarrierGateway;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Báo giá qua {@code /v2/shipping-order/preview} (timeout 3 giây — N4), tạo vận đơn {@code /v2/shipping-order/create} và hỏi
 * chi tiết {@code /v2/shipping-order/detail} (timeout 10 giây). Tạo vận đơn lỗi / quá hạn → hỏi lại theo
 * {@code client_order_code}: GHN có thể đã tạo đơn dù mình không nhận được phản hồi, khi đó dùng lại vận đơn đó thay vì
 * tạo vận đơn thứ hai (plan sửa C4 F2). Địa chỉ 2 cấp: {@code to_ward_code} mã phường v3 + {@code is_new_to_address}.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@ConditionalOnProperty(name = "genie.shipping.carrier-mode", havingValue = "http")
public class GhnCarrierGateway implements CarrierGateway {

    static final String DEFAULT_API = "https://online-gateway.ghn.vn/shiip/public-api";
    private static final int QUOTE_TIMEOUT_MS = 3_000;
    private static final int ORDER_TIMEOUT_MS = 10_000;

    private final RestClient quoteHttp;
    private final RestClient orderHttp;
    private final ObjectMapper json;
    private final long maxDeclaredValue;

    @Autowired
    public GhnCarrierGateway(RestClient.Builder builder, ObjectMapper json,
                             @Value("${GHN_API_URL:" + DEFAULT_API + "}") String url,
                             @Value("${genie.shipping.ghn.max-declared-value:5000000}") long maxDeclaredValue,
                             @Value("${genie.shipping.ghn.token:}") String token) {
        this(client(builder, url, token, QUOTE_TIMEOUT_MS), client(builder, url, token, ORDER_TIMEOUT_MS), json,
                maxDeclaredValue);
    }

    /** Cho test: hai client dựng sẵn (MockRestServiceServer). */
    GhnCarrierGateway(RestClient quoteHttp, RestClient orderHttp, ObjectMapper json, long maxDeclaredValue) {
        this.quoteHttp = quoteHttp;
        this.orderHttp = orderHttp;
        this.json = json;
        this.maxDeclaredValue = maxDeclaredValue;
    }

    private static RestClient client(RestClient.Builder builder, String url, String token, int timeoutMs) {
        var timeouts = new SimpleClientHttpRequestFactory();
        timeouts.setConnectTimeout(timeoutMs);
        timeouts.setReadTimeout(timeoutMs);
        return builder.clone().baseUrl(url).requestFactory(timeouts).defaultHeader("Token", token).build();
    }

    @Override
    public boolean serves(String carrier) {
        return "GHN".equals(carrier);
    }

    @Override
    public Quote quote(String carrier, Parcel parcel) {
        return new Quote(carrier, fee(call(quoteHttp, "/v2/shipping-order/preview", parcel.shopId(), body(parcel))), 2, false);
    }

    @Override
    public Waybill create(String carrier, Parcel parcel) {
        try {
            JsonNode data = call(orderHttp, "/v2/shipping-order/create", parcel.shopId(), body(parcel));
            String code = data.path("order_code").asText();
            if (code.isBlank()) {
                throw new IllegalStateException("GHN không trả mã vận đơn");
            }
            return new Waybill(carrier, code, fee(data));
        } catch (RuntimeException failed) {
            // Có thể GHN đã tạo đơn (quá hạn đọc phản hồi / trùng client_order_code ở lần bấm lại) → dùng lại
            Optional<String> existing = findByClientCode(parcel);
            if (existing.isEmpty()) {
                throw failed;
            }
            log.warn("GHN đã có vận đơn {} cho {} — dùng lại thay vì tạo mới", existing.get(), parcel.code());
            return new Waybill(carrier, existing.get(), feeOrFallback(carrier, parcel));
        }
    }

    @Override
    public Optional<Tracking> detail(String carrier, String trackingCode, Integer shopId) {
        JsonNode data = call(orderHttp, "/v2/shipping-order/detail", shopId, Map.of("order_code", trackingCode));
        return Optional.of(new Tracking(data.path("status").asText(),
                OffsetDateTime.parse(data.path("updated_date").asText())));
    }

    private Optional<String> findByClientCode(Parcel parcel) {
        try {
            JsonNode data = call(orderHttp, "/v2/shipping-order/detail-by-client-code", parcel.shopId(),
                    Map.of("client_order_code", parcel.code()));
            String code = data.path("order_code").asText();
            return code.isBlank() ? Optional.empty() : Optional.of(code);
        } catch (RuntimeException notFound) {
            return Optional.empty();
        }
    }

    /** Phí của vận đơn dùng lại: hỏi giá lại; GHN lỗi tiếp → phí khách đã trả. */
    private long feeOrFallback(String carrier, Parcel parcel) {
        try {
            return quote(carrier, parcel).fee();
        } catch (RuntimeException e) {
            return parcel.checkoutFee();
        }
    }

    private static long fee(JsonNode data) {
        JsonNode fee = data.path("total_fee");
        if (!fee.isNumber() || fee.asLong() < 0) {
            throw new IllegalStateException("GHN không trả phí vận chuyển");
        }
        return fee.asLong();
    }

    private Map<String, Object> body(Parcel p) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("client_order_code", p.code());
        body.put("payment_type_id", 1);          // shop trả phí ship (sàn thu của khách ở checkout)
        body.put("service_type_id", 2);          // hàng nhẹ
        body.put("required_note", "CHOXEMHANGKHONGTHU");
        body.put("is_new_to_address", true);
        body.put("to_name", p.address().path("recipient_name").asText());
        body.put("to_phone", p.address().path("phone_number").asText());
        body.put("to_address", p.address().path("full_address").asText());
        body.put("to_ward_code", p.address().path("ward_code").asText());
        body.put("weight", p.weight());
        body.put("length", p.length());
        body.put("width", p.width());
        body.put("height", p.height());
        // Khai giá cùng công thức với lúc báo phí (HttpGhnFeeClient): không khai thì mất hàng GHN chỉ đền mức tối thiểu
        body.put("insurance_value", Math.min(p.goodsValue(), maxDeclaredValue));
        body.put("cod_amount", p.cod());
        body.put("items", p.items());
        return body;
    }

    private JsonNode call(RestClient http, String path, Integer shopId, Object body) {
        if (shopId == null) {
            throw new IllegalStateException("Shop chưa có ghn_shop_id");
        }
        String raw = http.post().uri(path).header("ShopId", shopId.toString()).contentType(MediaType.APPLICATION_JSON)
                .body(body).retrieve().body(String.class);
        try {
            JsonNode parsed = json.readTree(raw);
            if (parsed.path("code").asInt() != 200) {
                throw new IllegalStateException("GHN từ chối " + path + ": " + parsed.path("message").asText());
            }
            return parsed.path("data");
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("GHN trả dữ liệu không đọc được", e);
        }
    }
}
