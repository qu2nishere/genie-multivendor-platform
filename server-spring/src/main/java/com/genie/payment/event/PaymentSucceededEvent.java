package com.genie.payment.event;

import java.util.List;

/**
 * Một phiên checkout vừa được thanh toán online thành công (UC-PAY-03; plan C3 D17). Phát trong transaction IPN / webhook;
 * người nghe {@code AFTER_COMMIT} gửi thông báo / email.
 *
 * @param method {@code VNPAY / VIETQR}
 */
public record PaymentSucceededEvent(long sessionId, String sessionCode, long userId, String method, String paymentCode,
                                    long amount, List<PaidOrder> orders) {

    public record PaidOrder(long orderId, String orderCode, long vendorUserId, long grandTotal) {
    }
}
