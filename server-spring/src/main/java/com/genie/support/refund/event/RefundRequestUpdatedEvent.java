package com.genie.support.refund.event;

/**
 * Shop xử lý yêu cầu (UC-SUP-02; plan C8 D20) — {@code action} ∈ {@code EVIDENCE_REQUESTED, APPROVED, REJECTED,
 * RETURN_RECEIVED, CLOSED}; {@code status} = trạng thái yêu cầu sau thao tác. Email {@code REFUND_REQUEST_UPDATE} (C11).
 */
public record RefundRequestUpdatedEvent(long refundRequestId, String code, long orderId, String orderCode,
                                        long customerId, long vendorUserId, String action, String status,
                                        String message) {
}
