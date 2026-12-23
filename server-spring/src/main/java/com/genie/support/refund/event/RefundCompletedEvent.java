package com.genie.support.refund.event;

import java.time.OffsetDateTime;

/**
 * Đã hoàn tiền cho khách (UC-SUP-04; plan C8 D12, D20) — {@code method} ∈ {@code VNPAY_API, MANUAL_TRANSFER, COINS_ONLY}. Email
 * {@code REFUND_COMPLETED} (C11). {@code coins} = số Điểm được hoàn lại; {@code transactionRef} = mã hoàn của VNPay
 * hoặc mã giao dịch ngân hàng khi chuyển khoản tay (NULLABLE — plan C11 G7); {@code at} = thời điểm hoàn.
 */
public record RefundCompletedEvent(long refundRequestId, String code, long orderId, String orderCode, long customerId,
                                   long amount, int coins, String method, String transactionRef, OffsetDateTime at) {
}
