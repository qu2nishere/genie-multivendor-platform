// Ký quỹ đổi theo trạng thái đơn (plan C4 D12, D13, H06.04; plan sửa C4 F1) — đồng bộ, cùng transaction đổi đơn
package com.genie.payment.escrow.application;

import com.genie.order.order.event.OrderStatusChangedEvent;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * <ul>
 *   <li>{@code DELIVERED} → hạn giải ngân = mốc giao + 7 ngày ({@link EscrowFacade#scheduleRelease} tự cộng);</li>
 *   <li>{@code RETURNED_TO_VENDOR} (COD) → đóng ký quỹ chưa thu + phí ship 2 chiều;</li>
 *   <li>đơn COD bị hủy trước khi giao (shop từ chối, khách hủy — C5) → đóng ký quỹ chưa thu.</li>
 * </ul>
 * Đơn online bị hủy / hoàn giữ ký quỹ {@code HELD} cho C8 hoàn tiền.
 */
@Component
@RequiredArgsConstructor
class EscrowOrderStatusListener {

    private static final Set<String> CANCELLED = Set.of("CANCELLED", "CANCELLED_BY_VENDOR", "AUTO_CANCELLED");

    private final EscrowFacade escrows;

    @EventListener
    public void changed(OrderStatusChangedEvent event) {
        if ("DELIVERED".equals(event.status())) {
            escrows.scheduleRelease(event.orderId(), event.occurredAt());
        } else if ("RETURNED_TO_VENDOR".equals(event.status()) && event.cod()) {
            escrows.closeUncollected(event.orderId());
        } else if (CANCELLED.contains(event.status()) && event.cod()) {
            escrows.closeCancelledCod(event.orderId());
        }
    }
}
