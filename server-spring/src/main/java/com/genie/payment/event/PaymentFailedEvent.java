package com.genie.payment.event;

/**
 * Một lần thanh toán online thất bại / khách hủy ở cổng (UC-PAY-03 b7; plan C3 D7) — phiên vẫn chờ, khách thanh toán lại được.
 *
 * @param gatewayCode mã phản hồi của cổng (VNPay {@code vnp_ResponseCode})
 */
public record PaymentFailedEvent(long sessionId, long userId, String method, String paymentCode, String gatewayCode) {
}
