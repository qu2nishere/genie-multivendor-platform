package com.genie.support.refund.event;

import java.time.OffsetDateTime;

/**
 * Khách vừa gửi yêu cầu trả hàng (UC-SUP-01; plan C8 D20) — phát trong transaction tạo yêu cầu; người nghe
 * {@code AFTER_COMMIT} (email {@code REFUND_REQUEST_NEW} của C11) báo shop.
 */
public record RefundRequestOpenedEvent(long refundRequestId, String code, long orderId, String orderCode,
                                       long customerId, long vendorUserId, long amount, OffsetDateTime shopDeadlineAt) {
}
