// Vận đơn đổi trạng thái chuẩn hóa (plan C4 N2, D10; plan sửa C4 — thêm chiều cho C8 D7 ReturnShipmentListener)
package com.genie.shipping.shipment.event;

import java.time.OffsetDateTime;

/**
 * Phát <b>đồng bộ</b> trong transaction ghi sự kiện hãng — người nghe đổi đơn / yêu cầu trả hàng cùng transaction.
 * Chiều đi ({@code OUTBOUND}) do order nghe; chiều về ({@code RETURN}, có {@code refundRequestId}) do support (C8) nghe.
 *
 * @param direction  {@code OUTBOUND | RETURN}
 * @param status     {@code ShipmentTrackingStatus} đã chuẩn hóa
 * @param occurredAt thời điểm hãng ghi nhận (không phải lúc nhận webhook)
 */
public record ShipmentStatusChangedEvent(long shipmentId, long orderId, String direction, Long refundRequestId,
                                         String trackingCode, String status, OffsetDateTime occurredAt) {

    public boolean outbound() {
        return "OUTBOUND".equals(direction);
    }
}
