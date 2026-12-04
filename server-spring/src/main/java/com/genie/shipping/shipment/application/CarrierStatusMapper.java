// Bảng chuẩn hóa trạng thái hãng → ShipmentTrackingStatus (UC-LOG-03 b7; plan C4 D10, H06.01)
package com.genie.shipping.shipment.application;

import com.genie.shipping.shipment.domain.ShipmentTrackingStatus;
import java.util.Locale;

/** Mã GHN + mã chung của bản giả lập các hãng khác. Mã lạ / {@code cancel} → {@code null} (giữ nguyên + cảnh báo). */
final class CarrierStatusMapper {

    private CarrierStatusMapper() {
    }

    static ShipmentTrackingStatus map(String raw) {
        return switch (raw.toLowerCase(Locale.ROOT)) {
            case "ready_to_pick", "picking", "awaiting_pickup" -> ShipmentTrackingStatus.AWAITING_PICKUP;
            case "picked", "picked_up" -> ShipmentTrackingStatus.PICKED_UP;
            case "storing", "transporting", "sorting", "in_transit" -> ShipmentTrackingStatus.IN_TRANSIT;
            case "delivering", "money_collect_delivering", "out_for_delivery" -> ShipmentTrackingStatus.OUT_FOR_DELIVERY;
            case "delivered" -> ShipmentTrackingStatus.DELIVERED;
            case "delivery_fail", "failed" -> ShipmentTrackingStatus.FAILED;
            case "waiting_to_return", "return", "return_transporting", "returning" -> ShipmentTrackingStatus.RETURNING;
            case "returned" -> ShipmentTrackingStatus.RETURNED;
            case "lost", "damage" -> ShipmentTrackingStatus.LOST;
            default -> null;
        };
    }

    /**
     * Chỉ cho đi tiến: luồng thuận theo thứ tự enum; {@code FAILED} được giao lại / hoàn / thất lạc; {@code RETURNING} chỉ
     * tới {@code RETURNED / LOST}; {@code DELIVERED / RETURNED / LOST} là điểm cuối.
     */
    static boolean advances(ShipmentTrackingStatus from, ShipmentTrackingStatus to) {
        if (to == null || from == to) {
            return false;
        }
        return switch (from) {
            case DELIVERED, RETURNED, LOST -> false;
            case RETURNING -> to == ShipmentTrackingStatus.RETURNED || to == ShipmentTrackingStatus.LOST;
            case FAILED -> to == ShipmentTrackingStatus.OUT_FOR_DELIVERY || to == ShipmentTrackingStatus.DELIVERED
                    || to == ShipmentTrackingStatus.RETURNING || to == ShipmentTrackingStatus.RETURNED
                    || to == ShipmentTrackingStatus.LOST;
            default -> to.ordinal() > from.ordinal();
        };
    }
}
