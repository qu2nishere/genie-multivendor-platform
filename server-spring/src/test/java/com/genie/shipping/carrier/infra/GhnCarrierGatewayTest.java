package com.genie.shipping.carrier.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.shipping.carrier.application.CarrierGateway.Item;
import com.genie.shipping.carrier.application.CarrierGateway.Parcel;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** GHN thật (plan C4 H04.05; plan sửa C4 S05.03): tạo vận đơn, GHN từ chối, lỗi nhưng đơn đã có ở GHN → dùng lại. */
class GhnCarrierGatewayTest {

    private static final String API = "https://ghn.test";
    private final ObjectMapper json = new ObjectMapper();
    private MockRestServiceServer server;
    private GhnCarrierGateway ghn;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(API).defaultHeader("Token", "tok");
        server = MockRestServiceServer.bindTo(builder).build();
        RestClient http = builder.build();
        ghn = new GhnCarrierGateway(http, http, json, 500_000);
    }

    private Parcel parcel() throws Exception {
        return parcel(150_000);
    }

    private Parcel parcel(long goodsValue) throws Exception {
        return new Parcel(1, 2, "TR-20261203-000001", 884120, 79, 79,
                json.readTree("{\"recipient_name\":\"Nguyễn Văn A\",\"phone_number\":\"0901234567\","
                        + "\"full_address\":\"25 Tôn Đức Thắng\",\"ward_code\":\"26740\"}"),
                800, 20, 15, 10, 150_000, 30_000, goodsValue, List.of(new Item("Áo thun (Đen / L)", "AT-DEN-L", 1)), null, null);
    }

    @Test
    void createsWaybillWithClientCodeAndCod() throws Exception {
        server.expect(once(), requestTo(API + "/v2/shipping-order/create"))
                .andExpect(header("Token", "tok")).andExpect(header("ShopId", "884120"))
                .andExpect(jsonPath("$.client_order_code").value("TR-20261203-000001"))
                .andExpect(jsonPath("$.cod_amount").value(150_000))
                .andExpect(jsonPath("$.insurance_value").value(150_000))
                .andExpect(jsonPath("$.required_note").value("CHOXEMHANGKHONGTHU"))
                .andExpect(jsonPath("$.items[0].name").value("Áo thun (Đen / L)"))
                .andExpect(jsonPath("$.items[0].code").value("AT-DEN-L"))
                .andExpect(jsonPath("$.items[0].price").doesNotExist())
                .andRespond(withSuccess("{\"code\":200,\"data\":{\"order_code\":\"GHN123\",\"total_fee\":32000}}",
                        MediaType.APPLICATION_JSON));
        var bill = ghn.create("GHN", parcel());
        assertThat(bill.trackingCode()).isEqualTo("GHN123");
        assertThat(bill.fee()).isEqualTo(32_000);
        server.verify();
    }

    /** Giá trên trần của tài khoản thì khai đúng trần, cả lúc tạo vận đơn lẫn lúc báo giá: khai quá là GHN từ chối. */
    @Test
    void declaredValueIsCappedAtTheAccountLimit() throws Exception {
        server.expect(once(), requestTo(API + "/v2/shipping-order/create"))
                .andExpect(jsonPath("$.insurance_value").value(500_000))
                .andRespond(withSuccess("{\"code\":200,\"data\":{\"order_code\":\"GHN9\",\"total_fee\":35000}}",
                        MediaType.APPLICATION_JSON));
        server.expect(once(), requestTo(API + "/v2/shipping-order/preview"))
                .andExpect(jsonPath("$.insurance_value").value(500_000))
                .andRespond(withSuccess("{\"code\":200,\"data\":{\"total_fee\":35000}}", MediaType.APPLICATION_JSON));
        ghn.create("GHN", parcel(1_250_000));
        ghn.quote("GHN", parcel(1_250_000));
        server.verify();
    }

    @Test
    void reusesWaybillAlreadyCreatedAtGhn() throws Exception {
        server.expect(once(), requestTo(API + "/v2/shipping-order/create"))
                .andRespond(withServerError());
        server.expect(once(), requestTo(API + "/v2/shipping-order/detail-by-client-code"))
                .andExpect(jsonPath("$.client_order_code").value("TR-20261203-000001"))
                .andRespond(withSuccess("{\"code\":200,\"data\":{\"order_code\":\"GHN123\"}}",
                        MediaType.APPLICATION_JSON));
        server.expect(once(), requestTo(API + "/v2/shipping-order/preview"))
                .andRespond(withSuccess("{\"code\":200,\"data\":{\"total_fee\":31000}}", MediaType.APPLICATION_JSON));
        var bill = ghn.create("GHN", parcel());
        assertThat(bill.trackingCode()).isEqualTo("GHN123");
        assertThat(bill.fee()).isEqualTo(31_000);
        server.verify();
    }

    @Test
    void rejectedOrderWithoutExistingWaybillFails() throws Exception {
        server.expect(once(), requestTo(API + "/v2/shipping-order/create"))
                .andRespond(withBadRequest().body("{\"code\":400,\"message\":\"Ward invalid\"}")
                        .contentType(MediaType.APPLICATION_JSON));
        server.expect(once(), requestTo(API + "/v2/shipping-order/detail-by-client-code"))
                .andRespond(withBadRequest().body("{\"code\":400,\"message\":\"not found\"}")
                        .contentType(MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> ghn.create("GHN", parcel())).isInstanceOf(RuntimeException.class);
        server.verify();
    }

    @Test
    void detailReadsStatusAndTime() {
        server.expect(once(), requestTo(API + "/v2/shipping-order/detail"))
                .andExpect(jsonPath("$.order_code").value("GHN123"))
                .andRespond(withSuccess("{\"code\":200,\"data\":{\"status\":\"delivered\","
                        + "\"updated_date\":\"2026-12-03T03:52:50.158Z\"}}", MediaType.APPLICATION_JSON));
        var tracking = ghn.detail("GHN", "GHN123", 884120).orElseThrow();
        assertThat(tracking.status()).isEqualTo("delivered");
        assertThat(tracking.at().getYear()).isEqualTo(2026);
    }
}
