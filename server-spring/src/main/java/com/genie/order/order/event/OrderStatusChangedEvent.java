// Đơn đổi trạng thái (ENTITY 5.2; plan C4 N1) — chỉ OrderLifecycleService phát; payment / C5 / C8 / C10 / C11 nghe
package com.genie.order.order.event;

import java.time.OffsetDateTime;

/**
 * Phát <b>đồng bộ</b> trong transaction đổi trạng thái (người nghe tiền — ký quỹ — chạy cùng transaction; email / thống kê
 * dùng {@code @TransactionalEventListener(AFTER_COMMIT)}).
 *
 * @param previousStatus / status {@code OrderStatus.name()}
 * @param paymentMethod  {@code COD / VNPAY / VIETQR}
 * @param occurredAt     mốc nghiệp vụ (giao thành công = giờ hãng báo, không phải giờ nhận webhook)
 */
public record OrderStatusChangedEvent(long orderId, String orderCode, long customerId, long vendorId,
                                      String previousStatus, String status, String paymentMethod,
                                      OffsetDateTime occurredAt) {

    public boolean cod() {
        return "COD".equals(paymentMethod);
    }
}
