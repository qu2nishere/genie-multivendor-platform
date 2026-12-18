package com.genie.support.refund.event;

/**
 * Sàn ra phán quyết (UC-SUP-03; plan C8 D14, D20) — {@code outcome} ∈ {@code REFUND_NOW, RETURN_THEN_REFUND, DENY,
 * CARRIER_FAULT}. Email {@code DISPUTE_RESULT} cho cả hai bên (C11).
 */
public record DisputeResolvedEvent(long refundRequestId, String code, long orderId, String orderCode, long customerId,
                                   long vendorUserId, String outcome, String verdict) {
}
