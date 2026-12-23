package com.genie.shipping.shipment.event;

import java.time.OffsetDateTime;

/**
 * Hãng báo trạng thái mới (vd {@code DELIVERED}) cho vận đơn đang {@code LOST} — chưa áp dụng, chờ nhân viên xác minh khoản đòi
 * (policy 10.6; plan sửa sổ cái L03.10). Phát đồng bộ trong transaction webhook.
 */
public record LostShipmentUpdatedEvent(long shipmentId, long orderId, String direction, String trackingCode,
                                       String status, OffsetDateTime occurredAt) {
}
