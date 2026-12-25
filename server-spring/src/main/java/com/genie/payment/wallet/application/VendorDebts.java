// Thu tiền shop khi ký quỹ không đủ: ví trước, thiếu thì ghi nợ và trừ dần (policy 11.4; plan 2026-12-22 P07.05, P07.06)
package com.genie.payment.wallet.application;

import com.genie.payment.ledger.application.LedgerGroup;
import com.genie.payment.ledger.application.LedgerPoster;
import com.genie.payment.ledger.domain.FinancialEventType;
import com.genie.payment.ledger.domain.LedgerAccount;
import com.genie.payment.wallet.domain.VendorDebt;
import com.genie.payment.wallet.domain.VendorDebtRepository;
import com.genie.payment.wallet.domain.WalletReferenceType;
import com.genie.payment.wallet.domain.WalletTransactionType;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ví không bao giờ âm và không đụng tiền đang chờ rút ({@code availableBalance}). Thứ tự khóa cố định ở mọi luồng: ký quỹ →
 * ví → nợ, nên hai yêu cầu chạy cùng lúc không khóa chéo.
 */
@Component
public class VendorDebts {

    /** Số thu được từ ví và số phải ghi nợ. */
    public record Collected(BigDecimal fromWallet, BigDecimal owed) {
    }

    private final WalletPoster wallets;
    private final VendorDebtRepository debts;
    private final LedgerPoster ledger;
    private final Clock clock;

    public VendorDebts(WalletPoster wallets, VendorDebtRepository debts, LedgerPoster ledger, Clock clock) {
        this.wallets = wallets;
        this.debts = debts;
        this.ledger = ledger;
        this.clock = clock;
    }

    /** Thu {@code amount} phí ship trả hàng của một đơn. Bút toán do người gọi ghi chung một nhóm. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Collected collectReturnShipping(long vendorUserId, long orderId, String orderCode, BigDecimal amount) {
        if (amount.signum() <= 0) {
            return new Collected(BigDecimal.ZERO, BigDecimal.ZERO);
        }
        BigDecimal fromWallet = wallets.lock(vendorUserId).availableBalance().max(BigDecimal.ZERO).min(amount);
        if (fromWallet.signum() > 0) {
            wallets.debit(vendorUserId, fromWallet, WalletTransactionType.DEBIT_RETURN_SHIPPING, WalletReferenceType.ORDER,
                    orderCode, "Phí ship trả hàng đơn " + orderCode);
        }
        BigDecimal owed = amount.subtract(fromWallet);
        if (owed.signum() > 0) {
            debts.save(VendorDebt.open(vendorUserId, orderId, owed, OffsetDateTime.now(clock)));
        }
        return new Collected(fromWallet, owed);
    }

    /**
     * Vừa giải ngân {@code credited} vào ví → trừ nợ cũ nhất trước, tối đa bằng số vừa nhận. Mỗi khoản một dòng ví riêng để
     * shop đọc được; bút toán Nợ {@code VENDOR_PAYABLE} / Có {@code VENDOR_RECEIVABLE}. Trả tổng đã trừ.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public BigDecimal repayFromRelease(long vendorUserId, long orderId, String orderCode, BigDecimal credited) {
        BigDecimal left = credited;
        for (VendorDebt d : debts.lockOpen(vendorUserId)) {
            if (left.signum() <= 0) {
                break;
            }
            BigDecimal paid = d.repay(left, OffsetDateTime.now(clock));
            debts.save(d);
            left = left.subtract(paid);
            wallets.debit(vendorUserId, paid, WalletTransactionType.DEBIT_DEBT_REPAYMENT, WalletReferenceType.ORDER,
                    orderCode, "Trừ nợ phí ship trả hàng (khoản #" + d.getId() + ")");
            ledger.post(LedgerGroup.of(orderCode).order(orderId).vendor(vendorUserId)
                    .debit(FinancialEventType.PAYOUT_ACCRUE, LedgerAccount.VENDOR_PAYABLE, paid)
                    .credit(FinancialEventType.PAYOUT_ACCRUE, LedgerAccount.VENDOR_RECEIVABLE, paid).build());
        }
        return credited.subtract(left);
    }
}
