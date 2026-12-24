// Tiền vào "TR{id}" = khách chuyển khoản VietQR (UC-PAY-03 nhánh SePay; plan C3 D9, D10, E06.04)
package com.genie.payment.sepay.application;

import com.genie.common.domain.PaymentMethod;
import com.genie.payment.escrow.application.EscrowFacade.OnlineChannel;
import com.genie.payment.vnpay.application.PaymentSuccessHandler;
import com.genie.payment.vnpay.domain.PaymentTransaction;
import com.genie.payment.vnpay.domain.PaymentTransactionRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Component;

/**
 * Đúng số tiền + giao dịch VietQR còn {@code PENDING} → cùng đường thành công với IPN VNPay ({@link PaymentSuccessHandler});
 * lệch tiền / giao dịch đã xong / không phải VietQR → không khớp (Staff xử lý tay). Phiên quá hạn nhưng cron chưa hủy →
 * vẫn chốt được (giữ chỗ còn {@code ACTIVE}); đơn đã tự hủy → ghi nợ hoàn khách (D10).
 */
@Component
public class PaymentTransferMatcher implements BankTransferMatcher {

    private final PaymentTransactionRepository transactions;
    private final PaymentSuccessHandler success;
    private final Clock clock;

    public PaymentTransferMatcher(PaymentTransactionRepository transactions, PaymentSuccessHandler success, Clock clock) {
        this.transactions = transactions;
        this.success = success;
        this.clock = clock;
    }

    @Override
    public boolean supports(Incoming in) {
        return "IN".equals(in.direction()) && ContentCodeParser.PAYMENT.equals(in.codePrefix()) && in.codeId() != null;
    }

    @Override
    public Result match(Incoming in) {
        PaymentTransaction tx = transactions.lockById(in.codeId()).orElse(null);
        if (tx == null) {
            return Result.unmatched("PAYMENT_NOT_FOUND");
        }
        if (tx.getPaymentMethod() != PaymentMethod.VIETQR) {
            return Result.unmatched("NOT_VIETQR_PAYMENT");
        }
        if (!tx.isPending()) {
            PaymentTransaction extra = success.onExtraTransfer(tx, BigDecimal.valueOf(in.amount()),
                    "SEPAY:" + in.sepayId(), in.rawJson());
            return Result.matched("PAYMENT", extra.getId(),
                    tx.isReceived() ? "DUPLICATE_PAYMENT_REFUND" : "LATE_PAYMENT_REFUND");
        }
        long expected = tx.getAmount().longValueExact();
        if (in.amount() != expected) {
            return Result.unmatched("AMOUNT_MISMATCH: cần " + expected + ", nhận " + in.amount());
        }
        PaymentSuccessHandler.Outcome outcome = success.onPaid(tx, "SEPAY:" + in.sepayId(), in.rawJson(),
                OnlineChannel.VIETQR, OffsetDateTime.now(clock));
        return switch (outcome) {
            case PAID -> Result.matched("PAYMENT", tx.getId());
            case ALREADY_COMPLETED -> Result.matched("PAYMENT", tx.getId(), "DUPLICATE_PAYMENT_REFUND");
            case LATE -> Result.matched("PAYMENT", tx.getId(), "LATE_PAYMENT_REFUND");
        };
    }
}
