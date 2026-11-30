package com.genie.shipping.shipment.application;

import com.genie.common.error.*;
import com.genie.shipping.shipment.domain.*;
import com.genie.shipping.shipment.event.ShipmentStatusChangedEvent;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
public class CarrierWebhookService {
    private final ShipmentTrackingRepository shipments;
    private final ShipmentEventRepository history;
    private final ApplicationEventPublisher events;
    private final Environment env;
    private final Clock clock;

    public CarrierType authenticate(String carrier, String supplied) {
        CarrierType type;
        try { type = CarrierType.valueOf(carrier.toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException e) { throw new BusinessException(ErrorCode.NOT_FOUND); }
        String secret = env.getProperty(type.name() + "_WEBHOOK_SECRET", "");
        if (secret.isBlank() || !MessageDigest.isEqual(secret.getBytes(StandardCharsets.UTF_8),
                supplied.getBytes(StandardCharsets.UTF_8))) throw new BusinessException(ErrorCode.UNAUTHORIZED);
        return type;
    }

    @Transactional
    public void apply(CarrierType carrier, String tracking, String raw, OffsetDateTime at, String location, String reason) {
        var shipment = shipments.findByCarrierTypeAndTrackingCode(carrier, tracking).orElse(null);
        if (shipment == null) {
            log.warn("Unknown {} waybill {}", carrier, tracking);
            return;
        }
        String key = tracking + "|" + raw + "|" + at.toInstant();
        if (history.existsByShipmentIdAndCarrierEventId(shipment.getId(), key)) return;
        boolean stale = history.findFirstByShipmentIdOrderByOccurredAtDescIdDesc(shipment.getId())
                .map(event -> at.isBefore(event.getOccurredAt())).orElse(false);
        history.save(ShipmentEvent.builder().shipmentId(shipment.getId()).carrierEventId(key).eventStatus(raw)
                .occurredAt(at).receivedAt(OffsetDateTime.now(clock)).location(location).description(reason).build());
        var status = CarrierStatusMapper.map(raw);
        if (status == null) log.warn("Unmapped {} shipment status {}", carrier, raw);
        if (stale || !CarrierStatusMapper.advances(shipment.getStatus(), status)) return;
        shipment.applyCarrierStatus(status, at);
        if (shipment.getDirection() == ShipmentDirection.OUTBOUND)
            events.publishEvent(new ShipmentStatusChangedEvent(shipment.getOrderId(), status.name(), at));
    }
}
