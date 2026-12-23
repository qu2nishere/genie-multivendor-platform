package com.genie.payment.settlement.domain;

/** ← LedgerSettlement.kind (ENTITY Phụ lục A, V45). */
public enum SettlementKind {
    /** VNPay chuyển tiền về ngân hàng của sàn: tất toán GATEWAY_CLEARING, phần chênh là phí cổng. */
    GATEWAY_PAYOUT,
    /** Sàn trả phí ship cho hãng: tất toán SHIPPING_PAYABLE, chênh hóa đơn vào MARKETING_EXPENSE. */
    CARRIER_PAYMENT,
    /** Hãng đền: tất toán CARRIER_CLAIM_RECEIVABLE, đền thiếu / dư vào CARRIER_LOSS_EXPENSE. */
    CARRIER_COMPENSATION
}
