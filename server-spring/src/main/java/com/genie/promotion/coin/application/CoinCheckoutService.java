package com.genie.promotion.coin.application;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.order.checkout.application.OrderCodeGenerator;
import com.genie.promotion.coin.domain.CoinTransactionType;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dùng Điểm Genie khi thanh toán (UC-PRO-10; plan C6 D9, X05.01) và hoàn lại khi phiên hết hạn / đơn bị hủy (D10).
 * Một lần đặt hàng trừ MỘT dòng {@code USED_AT_CHECKOUT} cho cả phiên ({@code reference_id = "checkout:{sessionId}"});
 * mỗi đơn con giữ phần của mình ở {@code orders.coin_used_count}; hủy đơn nào hoàn phần của đơn đó, giữ hạn lô gốc.
 */
@Service
public class CoinCheckoutService {

    private final CoinLedgerService ledger;

    public CoinCheckoutService(CoinLedgerService ledger) {
        this.ledger = ledger;
    }

    /** {@code reference_id} của dòng trừ cho một phiên checkout. */
    public static String sessionReference(long sessionId) {
        return "checkout:" + sessionId;
    }

    /**
     * Trừ {@code amount} Điểm trong transaction đặt hàng. Số dư lệch băm → {@code 422 GNE-PRO-4225} (đã báo động); thiếu
     * Điểm (vừa tiêu ở phiên khác) → {@code 422 GNE-PRO-4222}.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void spend(long userId, int amount, long sessionId, OffsetDateTime now) {
        if (amount <= 0) {
            return;
        }
        if (!ledger.intact(userId)) {
            throw new BusinessException(ErrorCode.COINS_LOCKED);
        }
        ledger.debit(userId, amount, CoinTransactionType.USED_AT_CHECKOUT, sessionReference(sessionId),
                "Dùng Điểm cho đơn " + OrderCodeGenerator.sessionCode(sessionId), now);
    }

    /** Hoàn phần Điểm của một đơn con (idempotent theo đơn). */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean refundOrder(long userId, long sessionId, long orderId, String orderCode, int amount,
                               OffsetDateTime now) {
        if (amount <= 0) {
            return false;
        }
        String debitRef = sessionReference(sessionId);
        return ledger.creditBack(userId, amount, debitRef, debitRef + ":order:" + orderId,
                "Hoàn Điểm đơn " + (orderCode == null ? "#" + orderId : orderCode), now);
    }
}
