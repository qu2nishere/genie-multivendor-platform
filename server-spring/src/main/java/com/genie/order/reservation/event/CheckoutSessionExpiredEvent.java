// Phiên checkout hết hạn thanh toán, các đơn PENDING_PAYMENT đã tự hủy (UC-ORD-08; plan 2026-12-06 C11 G10, J06.00)
package com.genie.order.reservation.event;

import java.util.List;

/**
 * Phát trong transaction của {@code ExpiredSessionSweeper} (bộ quét không đi qua {@code OrderLifecycleService} nên không
 * có {@code OrderStatusChangedEvent}). Người nghe đồng bộ ({@code @EventListener}) chạy trong cùng transaction — email
 * {@code ORDER_CANCELLED} của C11.
 *
 * @param orderIds các đơn vừa chuyển {@code AUTO_CANCELLED}
 */
public record CheckoutSessionExpiredEvent(long sessionId, long userId, List<Long> orderIds) {
}
