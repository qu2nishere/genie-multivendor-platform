package com.genie.payment.vnpay.domain;

/** ← PaymentRefund.purpose (ENTITY Phụ lục A, V44). */
public enum PaymentRefundPurpose {
    /** Hoàn theo yêu cầu trả hàng / hủy đơn (có refund_request_id). */
    REFUND_REQUEST,
    /** Khách trả lần hai cho phiên đã thanh toán. */
    DUPLICATE_PAYMENT,
    /** Tiền về sau khi phiên đã hết hạn và đơn đã tự hủy. */
    LATE_PAYMENT
}
