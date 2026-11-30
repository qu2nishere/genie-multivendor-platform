package com.genie.shipping.shipment.event;

import java.time.OffsetDateTime;

public record ShipmentStatusChangedEvent(long orderId, String status, OffsetDateTime occurredAt) {}
