// SePay báo tiền RA có nội dung TRRF{id} → hoàn tất lệnh chuyển khoản tay (UC-SUP-04; plan C8 D11, U05.03)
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
 * {@code TRRF{id}} — {@code id} là mã yêu cầu trả hàng (D9). Khớp khi lệnh hoàn là chuyển khoản tay, còn {@code PENDING} và
 * số tiền bằng đúng; lệch → {@code UNMATCHED} (router xếp vào hàng chờ, Staff xem) — không tự hoàn tất.
 */
@Component
public class RefundTransferMatcher implements BankTransferMatcher {

    private final PaymentRefundRepository refunds;
    private final RefundPaymentFacade facade;
    private final Clock clock;

    public RefundTransferMatcher(PaymentRefundRepository refunds, RefundPaymentFacade facade, Clock clock) {
        this.refunds = refunds;
        this.facade = facade;
        this.clock = clock;
    }

    @Override
    public boolean supports(Incoming in) {
        return "OUT".equals(in.direction()) && ContentCodeParser.REFUND.equals(in.codePrefix()) && in.codeId() != null;
    }

    @Override
    public Result match(Incoming in) {
        PaymentRefund pr = refunds.lockByRefundRequestId(in.codeId()).orElse(null);
        if (pr == null) {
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
        return Result.matched("REFUND", pr.getId());
    }
}
