package com.genie.order.order.event;

import java.time.OffsetDateTime;

/**
 * Đơn con đã được thanh toán (online: IPN / webhook thành công — UC-PAY-03; COD: đối soát với hãng — UC-LOG-03, chuỗi C4).
 * Phát trong transaction đổi trạng thái; người nghe sau commit dùng {@code @TransactionalEventListener}.
 *
 * @param paymentMethod {@code VNPAY / VIETQR / COD}
 */
public record OrderPaidEvent(long orderId, String orderCode, long checkoutSessionId, long customerId, long vendorUserId,
                             String paymentMethod, OffsetDateTime paidAt) {
}
