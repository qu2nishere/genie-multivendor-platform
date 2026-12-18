// Đơn COD vừa đối soát với hãng → hoàn tất ngay nếu khách đã xác nhận / quá 7 ngày (UC-LOG-03 b4; plan 2026-11-30 C5 Q14)
package com.genie.order.order.application;

import com.genie.order.order.event.OrderPaidEvent;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Đồng bộ, trong transaction đối soát của C4 ({@code OrderPaidEvent} nguồn COD). Hợp đồng với C4: ký quỹ đã {@code HELD}
 * TRƯỚC khi phát sự kiện. Đơn online ({@code VNPAY / VIETQR}) bỏ qua.
 */
@Component
public class CodRemittedCompletionListener {

    private final OrderLifecycleService lifecycle;
    private final Clock clock;

    public CodRemittedCompletionListener(OrderLifecycleService lifecycle, Clock clock) {
        this.lifecycle = lifecycle;
        this.clock = clock;
    }

    @EventListener
    public void onPaid(OrderPaidEvent e) {
        if (!"COD".equals(e.paymentMethod())) {
            return;
        }
        lifecycle.completeAfterRemittance(e.orderId(), OffsetDateTime.now(clock));
    }
}
