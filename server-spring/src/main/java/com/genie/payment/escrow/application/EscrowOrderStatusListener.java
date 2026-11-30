package com.genie.payment.escrow.application;

import com.genie.order.order.event.OrderStatusChangedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class EscrowOrderStatusListener {
    private final EscrowFacade escrows;

    @EventListener
    public void changed(OrderStatusChangedEvent event) {
        if ("DELIVERED".equals(event.status())) escrows.scheduleRelease(event.orderId(), event.occurredAt());
        if ("RETURNED_TO_VENDOR".equals(event.status())) escrows.closeUncollected(event.orderId());
    }
}
