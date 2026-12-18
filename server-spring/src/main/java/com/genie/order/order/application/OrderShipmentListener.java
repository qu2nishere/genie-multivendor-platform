// Vận đơn đổi trạng thái → đổi đơn (plan C4 N2, D10, H06.03) — shipping không import order nên báo qua sự kiện
package com.genie.order.order.application;

import com.genie.shipping.shipment.event.ShipmentStatusChangedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Đồng bộ, cùng transaction webhook: lỗi ở đây làm webhook trả lỗi để hãng gửi lại. Chỉ chiều đi; chiều về là C8. */
@Component
@RequiredArgsConstructor
class OrderShipmentListener {

    private final OrderLifecycleService lifecycle;

    @EventListener
    public void onShipmentStatusChanged(ShipmentStatusChangedEvent event) {
        if (event.outbound()) {
            lifecycle.applyShipmentStatus(event);
        }
    }
}
