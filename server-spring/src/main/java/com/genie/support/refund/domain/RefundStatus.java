package com.genie.support.refund.domain;

/**
 * Enum RefundStatus — ENTITY.md Phụ lục A. ← RefundRequest.status (9 trạng thái)
 */
public enum RefundStatus {                                                                     // ← RefundRequest.status (9 trạng thái)
    REQUESTED, AWAITING_EVIDENCE, SHOP_REJECTED, DISPUTED, AWAITING_RETURN_SHIPMENT, RETURN_FAILED, APPROVED, REJECTED, REFUNDED;

    /**
     * Yêu cầu còn mở (plan C8 N3, D25) — khớp {@code OrderReadFacts.OPEN_REFUND_STATUSES} của order (kiểm bằng
     * {@code OpenRefundStatusesTest}; order không import support nên không dùng chung hằng).
     */
    public static final java.util.Set<RefundStatus> OPEN = java.util.EnumSet.of(REQUESTED, AWAITING_EVIDENCE,
            SHOP_REJECTED, DISPUTED, AWAITING_RETURN_SHIPMENT, APPROVED);
}
