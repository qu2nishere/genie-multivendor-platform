package com.genie.shipping.carrier.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.genie.shipping.carrier.application.CarrierGateway.Coordinates;
import com.genie.shipping.carrier.application.CarrierGateway.Parcel;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Hãng giả lập (plan C4 D5): Genie Express nội thành ≤ 15 km / ≤ 30 kg; mã vận đơn ổn định theo mã gửi. */
class StubCarrierGatewayTest {

    private final StubCarrierGateway gateway = new StubCarrierGateway();
    private static final Coordinates SHOP = new Coordinates(10.7, 106.7);

    private static Parcel parcel(Coordinates to, int grams) {
        return new Parcel(1, 2, "TR-1", null, 79, 79, null, grams, 20, 15, 10, 0, 15000, 0, List.of(), SHOP, to);
    }

    @Test
    void localDeliveryRequiresBothCoordinatesAndRespectsDistanceAndWeight() {
        Coordinates near = new Coordinates(10.8, 106.7);   // ~11 km
        assertThat(gateway.create("GENIE_EXPRESS", parcel(near, 30_000)).trackingCode())
                .isEqualTo("GENIE_EXPRESS-TR-1");
        for (Parcel ineligible : List.of(parcel(near, 30_001), parcel(null, 500),
                parcel(new Coordinates(11.8, 106.7), 500))) {
            assertThatThrownBy(() -> gateway.quote("GENIE_EXPRESS", ineligible))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void returnWaybillCodeDiffersFromOutbound() {
        Parcel outbound = parcel(null, 500);
        assertThat(gateway.create("GHN", outbound).trackingCode()).isEqualTo("GHN-TR-1");
        assertThat(gateway.create("GHN", outbound.withCode("TR-1-R9")).trackingCode()).isEqualTo("GHN-TR-1-R9");
        assertThat(gateway.create("GHN", outbound).trackingCode()).isEqualTo("GHN-TR-1");   // gọi lại → cùng mã
    }
}
