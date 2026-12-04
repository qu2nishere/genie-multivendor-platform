package com.genie.support.refund.event;

/**
 * Đã hoàn tiền cho khách (UC-SUP-04; plan C8 D12, D20) — {@code method} ∈ {@code VNPAY_API, MANUAL_TRANSFER}. Email
 * {@code REFUND_COMPLETED} (C11). {@code coins} = số Điểm được hoàn lại.
 */
public record RefundCompletedEvent(long refundRequestId, String code, long orderId, String orderCode, long customerId,
                                   long amount, int coins, String method) {
}
