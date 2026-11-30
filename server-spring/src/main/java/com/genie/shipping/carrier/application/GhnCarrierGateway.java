package com.genie.shipping.carrier.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@ConditionalOnProperty(name="CARRIER_MODE",havingValue="http")
public class GhnCarrierGateway implements CarrierGateway {
    private final RestClient http;
    private final ObjectMapper json;

    public GhnCarrierGateway(RestClient.Builder builder, ObjectMapper json,
            @Value("${GHN_API_URL:https://online-gateway.ghn.vn/shiip/public-api}") String url,
            @Value("${genie.shipping.ghn.token:}") String token) {
        var timeouts = new SimpleClientHttpRequestFactory();
        timeouts.setConnectTimeout(3000);
        timeouts.setReadTimeout(3000);
        this.http = builder.baseUrl(url).requestFactory(timeouts).defaultHeader("Token",token).build();
        this.json = json;
    }

    public Quote quote(String carrier, Parcel parcel) {
        var result = submit("preview",parcel);
        return new Quote(carrier,fee(result),2,false);
    }

    public Waybill create(String carrier, Parcel parcel) {
        var result = submit("create",parcel);
        String code = result.path("order_code").asText();
        if (code.isBlank()) throw new IllegalStateException("GHN returned no waybill");
        return new Waybill(carrier,code,fee(result));
    }

    public record Detail(String status, java.time.OffsetDateTime at) {}

    public Detail detail(String trackingCode,int shopId) {
        String raw = http.post().uri("/v2/shipping-order/detail").header("ShopId",Integer.toString(shopId))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("order_code",trackingCode)).retrieve().body(String.class);
        try {
            var result=json.readTree(raw);
            if (result.path("code").asInt()!=200) throw new IllegalStateException("GHN detail failed");
            var data=result.path("data");
            return new Detail(data.path("status").asText(),java.time.OffsetDateTime.parse(data.path("updated_date").asText()));
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) { throw new IllegalStateException(e); }
    }

    private long fee(JsonNode result) {
        var fee = result.path("total_fee");
        if (!fee.isNumber() || fee.asLong() < 0) throw new IllegalStateException("Missing carrier fee");
        return fee.asLong();
    }

    private JsonNode submit(String operation, Parcel p) {
        if (p.shopId() == null) throw new IllegalStateException("Missing GHN shop id");
        Map<String,Object> body = new LinkedHashMap<>();
        body.put("client_order_code",p.code());
        body.put("payment_type_id",1);
        body.put("service_type_id",2);
        body.put("required_note","CHOXEMHANGKHONGTHU");
        body.put("is_new_to_address",true);
        body.put("to_name",p.address().path("recipient_name").asText());
        body.put("to_phone",p.address().path("phone_number").asText());
        body.put("to_address",p.address().path("full_address").asText());
        body.put("to_ward_code",p.address().path("ward_code").asText());
        body.put("weight",p.weight());
        body.put("length",p.length());
        body.put("width",p.width());
        body.put("height",p.height());
        body.put("cod_amount",p.cod());
        body.put("items",p.items());
        String response = http.post().uri("/v2/shipping-order/"+operation).header("ShopId",p.shopId().toString())
                .contentType(MediaType.APPLICATION_JSON).body(body).retrieve().body(String.class);
        try {
            var parsed = json.readTree(response);
            if (parsed.path("code").asInt() != 200) throw new IllegalStateException("GHN rejected " + operation);
            return parsed.path("data");
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) { throw new IllegalStateException(e); }
    }
}
