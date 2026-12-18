// Ký quỹ đổi theo trạng thái đơn do hãng vận chuyển (plan C4 D12, D13, H06.04) — đồng bộ, cùng transaction đổi đơn
package com.genie.payment.escrow.application;

import com.genie.order.order.event.OrderStatusChangedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * <ul>
 *   <li>{@code DELIVERED} → hạn giải ngân = mốc giao + 7 ngày ({@link EscrowFacade#scheduleRelease} tự cộng);</li>
 *   <li>{@code RETURNED_TO_VENDOR} → ký quỹ COD chưa thu đóng + phí ship 2 chiều (đơn online: C8 hoàn, ký quỹ giữ).</li>
 * </ul>
 * Đơn COD bị hủy trước khi giao (khách — C5, shop — C4) đóng ký quỹ ngay trong {@code OrderLifecycleService} qua
 * {@code OrderEscrowGateway.closeUnfunded}, không qua đây.
 */
@Component
@RequiredArgsConstructor
class EscrowOrderStatusListener {

    private final EscrowFacade escrows;

    @EventListener
    public void changed(OrderStatusChangedEvent event) {
        if ("DELIVERED".equals(event.to())) {
            escrows.scheduleRelease(event.orderId(), event.at());
        } else if ("RETURNED_TO_VENDOR".equals(event.to())) {
            escrows.closeUncollected(event.orderId());
        }
    }
}
