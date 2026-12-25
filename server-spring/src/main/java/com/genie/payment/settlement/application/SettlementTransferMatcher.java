// SePay báo tiền RA có nội dung TRST{id} → ghi sổ phiếu trả hãng (plan sửa sổ cái L06.04)
package com.genie.payment.settlement.application;

import com.genie.payment.sepay.application.BankTransferMatcher;
import com.genie.payment.sepay.application.ContentCodeParser;
import com.genie.payment.sepay.domain.BankTransactionRepository;
import org.springframework.stereotype.Component;

/** Đúng phiếu {@code PENDING} + đúng số hóa đơn → {@code POSTED}; lệch / đã ghi / đã hủy → {@code UNMATCHED}, chờ người. */
@Component
public class SettlementTransferMatcher implements BankTransferMatcher {

    private final SettlementService settlements;
    private final BankTransactionRepository bank;

    public SettlementTransferMatcher(SettlementService settlements, BankTransactionRepository bank) {
        this.settlements = settlements;
        this.bank = bank;
    }

    @Override
    public boolean supports(Incoming in) {
        return "OUT".equals(in.direction()) && ContentCodeParser.SETTLEMENT.equals(in.codePrefix()) && in.codeId() != null;
    }

    @Override
    public Result match(Incoming in) {
        String problem = settlements.postCarrierPayment(in.codeId(), bank.findById(in.bankTransactionId()).orElseThrow());
        return problem == null ? Result.matched("SETTLEMENT", in.codeId()) : Result.unmatched(problem);
    }
}
