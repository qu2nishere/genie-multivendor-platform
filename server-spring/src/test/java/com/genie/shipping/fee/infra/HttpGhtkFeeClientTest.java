package com.genie.shipping.fee.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.genie.shipping.fee.application.Parcel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Phí GHTK thật qua GET /services/shipment/fee (địa giới 2 cấp) — OK, cap bảo hiểm, header đối tác, lỗi. */
class HttpGhtkFeeClientTest {

    private static final Parcel P = new Parcel(5L, 202, 6849866, 1000001, "1003580", "ĐĂNG QUÂN", "0374389294",
            "8 Khổng Tử, Phường Thủ Đức, Hồ Chí Minh", 500, null, null, null, 25_000_000L, false, null,
            "TP. Hồ Chí Minh", "Quận 1", "P. Bến Nghé", "Hồ Chí Minh", "Phường Thủ Đức");

    private MockRestServiceServer server;
    private HttpGhtkFeeClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://ghtk.test");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new HttpGhtkFeeClient(builder.build(), "ghtk-tok", "");
    }

    @Test
    void returnsTotalFeeAndCapsInsuranceValue() {
        server.expect(once(), requestTo(containsString("https://ghtk.test/services/shipment/fee")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Token", "ghtk-tok"))
                .andExpect(headerDoesNotExist("X-Client-Source"))
                .andExpect(queryParam("weight", "500"))
                .andExpect(queryParam("value", "20000000"))
                .andRespond(withSuccess(
                        "{\"success\":true,\"fee\":{\"name\":\"local1\",\"fee\":23100,\"insurance_fee\":0,\"ship_fee_only\":22000}}",
                        MediaType.APPLICATION_JSON));
        assertThat(client.fee(P)).isEqualTo(23_100);
        server.verify();
    }

    @Test
    void sendsClientSourceHeaderWhenConfigured() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://ghtk.test");
        MockRestServiceServer customServer = MockRestServiceServer.bindTo(builder).build();
        HttpGhtkFeeClient withSource = new HttpGhtkFeeClient(builder.build(), "ghtk-tok", "S12345");

        customServer.expect(once(), requestTo(containsString("https://ghtk.test/services/shipment/fee")))
                .andExpect(header("Token", "ghtk-tok"))
                .andExpect(header("X-Client-Source", "S12345"))
                .andRespond(withSuccess("{\"success\":true,\"fee\":{\"fee\":31500}}", MediaType.APPLICATION_JSON));
        assertThat(withSource.fee(P)).isEqualTo(31_500);
        customServer.verify();
    }

    @Test
    void successFalseThrowsForFallback() {
        server.expect(once(), requestTo(containsString("/services/shipment/fee")))
                .andRespond(withSuccess("{\"success\":false,\"message\":\"Thiếu địa chỉ\"}",
                        MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.fee(P)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void serverErrorThrowsForFallback() {
        server.expect(once(), requestTo(containsString("/services/shipment/fee")))
                .andRespond(withServerError());
        assertThatThrownBy(() -> client.fee(P)).isInstanceOf(RuntimeException.class);
    }

    @Test
    void missingTokenFailsFast() {
        assertThatThrownBy(() -> new HttpGhtkFeeClient(RestClient.create(), "  ", "").fee(P))
                .isInstanceOf(IllegalStateException.class);
    }
}
