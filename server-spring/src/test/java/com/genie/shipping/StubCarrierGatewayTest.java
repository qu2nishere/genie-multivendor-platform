package com.genie.shipping;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.shipping.carrier.application.CarrierGateway.Parcel;
import com.genie.shipping.carrier.application.StubCarrierGateway;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class StubCarrierGatewayTest {
    private final StubCarrierGateway gateway = new StubCarrierGateway();
    private final ObjectMapper json = new ObjectMapper();

    private Parcel parcel(String coordinates, int grams) throws Exception {
        return new Parcel(1, 2, "TR-1", null, 79, 79, json.readTree(coordinates),
                grams, 20, 15, 10, 0, 15000, List.of());
    }

    @Test void localDeliveryRequiresBothCoordinatesAndRespectsDistanceAndWeight() throws Exception {
        String near = "{\"pickup_lat\":10.7,\"pickup_lng\":106.7,\"lat\":10.8,\"lng\":106.7}";
        assertThat(gateway.create("GENIE_EXPRESS", parcel(near, 30000)).trackingCode())
                .isEqualTo("GENIE_EXPRESS-TR-1");
        for (Parcel ineligible : List.of(parcel(near, 30001), parcel("{}", 500),
                parcel(near.replace("10.8", "11.8"), 500))) {
            assertThatThrownBy(() -> gateway.quote("GENIE_EXPRESS", ineligible))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
