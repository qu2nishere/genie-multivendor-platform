package com.genie.support.refund.domain;

/**
 * Enum DisputeOutcome — phán quyết của sàn ({@code refund_requests.dispute_outcome}, V32; API_SPEC 11.4 — plan C8 D14).
 * {@code REFUND_NOW} / {@code RETURN_THEN_REFUND}: người mua đúng · {@code DENY}: người bán đúng · {@code CARRIER_FAULT}: lỗi
 * hãng vận chuyển — sàn ứng tiền hoàn khách, shop vẫn được giải ngân.
 */
public enum DisputeOutcome { REFUND_NOW, RETURN_THEN_REFUND, DENY, CARRIER_FAULT }
