package com.genie.payment.event;

import java.time.OffsetDateTime;

/**
 * Một lệnh hoàn tiền vừa thành công (UC-SUP-04; plan C8 D10, D11, D12) — cổng VNPay xác nhận, SePay khớp tiền ra
 * {@code TRRF{id}} hoặc Staff xác nhận chuyển khoản tay. Phát <b>đồng bộ</b> trong transaction ghi lệnh hoàn: support nghe
 * bằng {@code @EventListener} và ghi nhận yêu cầu / đơn / ký quỹ / sổ cái trong cùng transaction (plan C8 N1).
 *
 * @param method {@code VNPAY_API | MANUAL_TRANSFER}
 */
public record PaymentRefundSucceededEvent(long paymentRefundId, long refundRequestId, long amount, String method,
                                          String gatewayRefundId, String bankReference, OffsetDateTime at) {
}
