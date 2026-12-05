package com.genie.shipping.shipment.domain;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ShipmentTrackingRepository extends JpaRepository<ShipmentTracking, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    java.util.Optional<ShipmentTracking> findByCarrierTypeAndTrackingCode(CarrierType carrier, String trackingCode);
}
