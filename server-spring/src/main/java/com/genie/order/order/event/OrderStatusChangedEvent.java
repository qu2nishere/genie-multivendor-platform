package com.genie.order.order.event;

import java.time.OffsetDateTime;

/**
 * Đơn con vừa đổi trạng thái qua {@code OrderLifecycleService} (UC-ORD-10, 11, 12; C4 dùng chung — UC-LOG-*). Phát trong
 * transaction đổi trạng thái; người nghe đồng bộ ({@code @EventListener}) chạy trong cùng transaction, người nghe sau commit
 * dùng {@code @TransactionalEventListener}. Chỉ chứa id và giá trị (không chứa entity).
 *
 * @param from    trạng thái cũ ({@code OrderStatus} dạng chữ)
 * @param to      trạng thái mới
 * @param actor   {@code CUSTOMER / VENDOR / SYSTEM}
 * @param reason  mã lý do (vd {@code CHANGE_OF_MIND}, {@code BUYER_CONFIRMED}, {@code AUTO_COMPLETE_7D}) — NULLABLE
 */
public record OrderStatusChangedEvent(long orderId, String orderCode, long customerId, long vendorUserId, String from,
                                      String to, String actor, String reason, OffsetDateTime at) {
}
