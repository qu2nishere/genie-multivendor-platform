// Ký quỹ một đơn đã giải ngân vào ví shop (UC-PAY-07 b3; plan C3 D15, D17, E07.01) — chỉ ID + giá trị
package com.genie.payment.event;

import java.math.BigDecimal;

/** Phát trong transaction giải ngân; nghe {@code AFTER_COMMIT} để báo shop {@code WALLET_CREDITED}. */
public record EscrowReleasedEvent(long escrowId, long orderId, String orderCode, long vendorUserId, BigDecimal netAmount,
                                  BigDecimal balanceAfter, String trigger) {
}
