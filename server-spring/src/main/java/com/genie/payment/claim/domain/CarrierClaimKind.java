package com.genie.payment.claim.domain;

/** ← CarrierClaim.kind (ENTITY Phụ lục A, V43). */
public enum CarrierClaimKind {
    /** Hãng làm mất kiện khi đi giao. */
    LOST_OUTBOUND,
    /** Hãng làm mất hàng khách trả trên đường về shop. */
    LOST_RETURN,
    /** Hàng vỡ khi khách nhận, sàn kết luận lỗi hãng (plan C8 D14). */
    DELIVERED_DAMAGED
}
