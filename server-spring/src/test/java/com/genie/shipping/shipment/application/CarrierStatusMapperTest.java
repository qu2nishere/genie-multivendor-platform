package com.genie.shipping.shipment.application;

import static com.genie.shipping.shipment.domain.ShipmentTrackingStatus.AWAITING_PICKUP;
import static com.genie.shipping.shipment.domain.ShipmentTrackingStatus.DELIVERED;
import static com.genie.shipping.shipment.domain.ShipmentTrackingStatus.FAILED;
import static com.genie.shipping.shipment.domain.ShipmentTrackingStatus.IN_TRANSIT;
import static com.genie.shipping.shipment.domain.ShipmentTrackingStatus.LOST;
import static com.genie.shipping.shipment.domain.ShipmentTrackingStatus.OUT_FOR_DELIVERY;
import static com.genie.shipping.shipment.domain.ShipmentTrackingStatus.PICKED_UP;
import static com.genie.shipping.shipment.domain.ShipmentTrackingStatus.RETURNED;
import static com.genie.shipping.shipment.domain.ShipmentTrackingStatus.RETURNING;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Bảng chuẩn hóa GHN (plan C4 D10, H06.06) + luật chỉ tiến (N5). */
class CarrierStatusMapperTest {

    @ParameterizedTest
    @CsvSource({
            "ready_to_pick,AWAITING_PICKUP", "picking,AWAITING_PICKUP", "picked,PICKED_UP", "storing,IN_TRANSIT",
            "transporting,IN_TRANSIT", "sorting,IN_TRANSIT", "delivering,OUT_FOR_DELIVERY",
            "money_collect_delivering,OUT_FOR_DELIVERY", "delivered,DELIVERED", "delivery_fail,FAILED",
            "waiting_to_return,RETURNING", "return,RETURNING", "return_transporting,RETURNING", "returning,RETURNING",
            "returned,RETURNED", "lost,LOST", "damage,LOST", "DELIVERED,DELIVERED"})
    void mapsGhnStatuses(String raw, String expected) {
        assertThat(CarrierStatusMapper.map(raw)).hasToString(expected);
    }

    @ParameterizedTest
    @CsvSource({"cancel", "something_new"})
    void unknownOrCancelKeepsStatus(String raw) {
        assertThat(CarrierStatusMapper.map(raw)).isNull();
    }

    @org.junit.jupiter.api.Test
    void onlyMovesForward() {
        assertThat(CarrierStatusMapper.advances(AWAITING_PICKUP, PICKED_UP)).isTrue();
        assertThat(CarrierStatusMapper.advances(IN_TRANSIT, PICKED_UP)).isFalse();         // sự kiện cũ tới muộn
        assertThat(CarrierStatusMapper.advances(OUT_FOR_DELIVERY, OUT_FOR_DELIVERY)).isFalse();
        assertThat(CarrierStatusMapper.advances(FAILED, OUT_FOR_DELIVERY)).isTrue();         // giao lại
        assertThat(CarrierStatusMapper.advances(FAILED, IN_TRANSIT)).isFalse();
        assertThat(CarrierStatusMapper.advances(RETURNING, DELIVERED)).isFalse();
        assertThat(CarrierStatusMapper.advances(RETURNING, RETURNED)).isTrue();
        assertThat(CarrierStatusMapper.advances(DELIVERED, RETURNING)).isFalse();
        assertThat(CarrierStatusMapper.advances(LOST, DELIVERED)).isFalse();
        assertThat(CarrierStatusMapper.advances(OUT_FOR_DELIVERY, null)).isFalse();
    }
}
