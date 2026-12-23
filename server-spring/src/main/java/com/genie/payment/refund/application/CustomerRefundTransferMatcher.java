// SePay báo tiền RA có nội dung TRDP{id} → hoàn tất lệnh hoàn khoản trả trùng / trả trễ (plan sửa sổ cái L05.03)
package com.genie.payment.refund.application;

import com.genie.payment.sepay.application.BankTransferMatcher;
import com.genie.payment.sepay.application.ContentCodeParser;
import com.genie.payment.vnpay.domain.PaymentRefund;
import com.genie.payment.vnpay.domain.PaymentRefundRepository;
import com.genie.payment.vnpay.domain.PaymentRefundStatus;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Component;

/**
 * Bộ khớp riêng vì {@code TRRF{id}} là mã yêu cầu trả hàng còn {@code TRDP{id}} là mã lệnh hoàn. Khớp khi lệnh là chuyển khoản
 * tay của khoản trả trùng / trả trễ, còn {@code PENDING} và đúng số tiền; lệch → {@code UNMATCHED}, không tự hoàn tất.
 */
@Component
public class CustomerRefundTransferMatcher implements BankTransferMatcher {

    private final PaymentRefundRepository refunds;
    private final RefundPaymentFacade facade;
    private final Clock clock;

    public CustomerRefundTransferMatcher(PaymentRefundRepository refunds, RefundPaymentFacade facade, Clock clock) {
        this.refunds = refunds;
        this.facade = facade;
        this.clock = clock;
    }

    @Override
    public boolean supports(Incoming in) {
        return "OUT".equals(in.direction()) && ContentCodeParser.CUSTOMER_REFUND.equals(in.codePrefix()) && in.codeId() != null;
    }

    @Override
    public Result match(Incoming in) {
        PaymentRefund pr = refunds.lockById(in.codeId()).orElse(null);
        if (pr == null || !pr.isCustomerRefund()) {
            return Result.unmatched("REFUND_NOT_FOUND");
        }
        if (!pr.isManual()) {
            return Result.unmatched("NOT_MANUAL_REFUND");
        }
        if (pr.getStatus() == PaymentRefundStatus.SUCCESS) {
            return Result.unmatched("ALREADY_REFUNDED");
        }
        long expected = pr.getAmount().longValueExact();
        if (in.amount() != expected) {
            return Result.unmatched("AMOUNT_MISMATCH: cần " + expected + ", chuyển " + in.amount());
        }
        facade.succeed(pr, null, in.referenceCode(), OffsetDateTime.now(clock));
        return Result.matched("CUSTOMER_REFUND", pr.getId());
    }
}
