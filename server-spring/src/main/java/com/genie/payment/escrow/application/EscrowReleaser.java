// Giải ngân MỘT ký quỹ đã khóa: ký quỹ RELEASED → ví shop + sổ cái + nhật ký (UC-PAY-07; ENTITY 6.3–6.7; plan C3 D12, D15, E07.01)
package com.genie.payment.escrow.application;

import com.genie.common.audit.AuditAction;
import com.genie.common.audit.AuditActor;
import com.genie.common.audit.AuditLogger;
import com.genie.common.security.ClientInfo;
import com.genie.payment.escrow.domain.EscrowLedger;
import com.genie.payment.escrow.domain.EscrowLedgerRepository;
import com.genie.payment.event.EscrowReleasedEvent;
import com.genie.payment.ledger.application.LedgerGroup;
import com.genie.payment.ledger.application.LedgerPoster;
import com.genie.payment.ledger.domain.FinancialEventType;
import com.genie.payment.ledger.domain.LedgerAccount;
import com.genie.payment.wallet.application.VendorDebts;
import com.genie.payment.wallet.application.WalletPoster;
import com.genie.payment.wallet.domain.WalletReferenceType;
import com.genie.payment.wallet.domain.WalletTransaction;
import com.genie.payment.wallet.domain.WalletTransactionType;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Người gọi đã khóa dòng ký quỹ ({@code FOR UPDATE}) và kiểm nó còn {@code HELD}. Trong CÙNG transaction:
 * <ol>
 *   <li>{@link EscrowLedger#release} ({@code RELEASED}, {@code released_at});</li>
 *   <li>{@link WalletPoster#credit} {@code CREDIT_ESCROW_RELEASE} đúng {@code net_amount} (ví khóa {@code FOR UPDATE}, kiểm +
 *       niêm phong hash);</li>
 *   <li>một nhóm bút toán cân — Nợ {@code ESCROW_LIABILITY} = tiền hàng / Có {@code COMMISSION_REVENUE} = hoa hồng,
 *       {@code SHIPPING_PAYABLE} = phần ship shop hỗ trợ, {@code VENDOR_PAYABLE} = thực nhận. Chi phí sàn tài trợ (voucher
 *       sàn / freeship / Điểm) đã ghi lúc tiền vào ({@code ESCROW_IN} — D12) nên không ghi lại; {@code ESCROW_LIABILITY}
 *       của đơn về 0;</li>
 *   <li>phí ship trả hàng shop chịu ({@code return_shipping_charge}): trừ trong ký quỹ, thiếu thì ví, thiếu nữa thì ghi nợ;
 *       shop đang nợ thì trừ ngay vào tiền vừa giải ngân ({@link VendorDebts});</li>
 *   <li>{@link ShippingCostLedger}: phí hãng chưa ai chịu (vượt mức shop chịu, lượt hoàn về) → sàn chịu;</li>
 *   <li>nhật ký {@code ESCROW_RELEASED} (hệ thống) + sự kiện {@link EscrowReleasedEvent} (thông báo sau commit).</li>
 * </ol>
 * Lỗi bất kỳ bước nào (ví sai hash, sổ lệch) → rollback cả ký quỹ.
 */
@Component
public class EscrowReleaser {

    private final EscrowLedgerRepository escrows;
    private final WalletPoster wallets;
    private final LedgerPoster ledger;
    private final ShippingCostLedger shippingCosts;
    private final VendorDebts debts;
    private final AuditLogger audit;
    private final ApplicationEventPublisher events;

    public EscrowReleaser(EscrowLedgerRepository escrows, WalletPoster wallets, LedgerPoster ledger,
                          ShippingCostLedger shippingCosts, VendorDebts debts, AuditLogger audit, ApplicationEventPublisher events) {
        this.escrows = escrows;
        this.wallets = wallets;
        this.ledger = ledger;
        this.shippingCosts = shippingCosts;
        this.debts = debts;
        this.audit = audit;
        this.events = events;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public WalletTransaction release(EscrowLedger e, OffsetDateTime now, String trigger) {
        String orderCode = escrows.orderCodeOf(e.getOrderId()).orElse("ORDER-" + e.getOrderId());
        BigDecimal gross = e.getGrossAmount();
        BigDecimal commission = e.getCommissionFee();
        BigDecimal subsidy = e.getShopShippingSubsidy();
        BigDecimal returnCharge = e.returnChargeCoveredByEscrow();
        BigDecimal net = e.release(now);
        if (gross.compareTo(commission.add(subsidy).add(returnCharge).add(net)) != 0) {
            throw new IllegalStateException("Ký quỹ đơn " + orderCode + " lệch: tiền hàng " + gross + " ≠ hoa hồng "
                    + commission + " + ship shop hỗ trợ " + subsidy + " + ship trả hàng " + returnCharge + " + thực nhận "
                    + net);
        }
        escrows.save(e);

        WalletTransaction credit = null;
        if (net.signum() > 0) {
            credit = wallets.credit(e.getVendorId(), net, WalletTransactionType.CREDIT_ESCROW_RELEASE,
                    WalletReferenceType.ORDER, orderCode, "Tiền bán hàng đơn " + orderCode);
        }
        ledger.post(LedgerGroup.of(orderCode).order(e.getOrderId()).vendor(e.getVendorId())
                .debit(FinancialEventType.ESCROW_RELEASE, LedgerAccount.ESCROW_LIABILITY, gross.subtract(returnCharge))
                .credit(FinancialEventType.COMMISSION, LedgerAccount.COMMISSION_REVENUE, commission)
                .credit(FinancialEventType.ESCROW_RELEASE, LedgerAccount.SHIPPING_PAYABLE, subsidy)
                .credit(FinancialEventType.PAYOUT_ACCRUE, LedgerAccount.VENDOR_PAYABLE, net)
                .build());
        shippingCosts.chargeVendor(e, orderCode, returnCharge);
        shippingCosts.settle(e, orderCode, false);
        BigDecimal repaid = net.signum() > 0
                ? debts.repayFromRelease(e.getVendorId(), e.getOrderId(), orderCode, net) : BigDecimal.ZERO;

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("order_code", orderCode);
        details.put("vendor_id", e.getVendorId());
        details.put("gross_amount", gross.longValue());
        details.put("commission_fee", commission.longValue());
        details.put("shop_shipping_subsidy", subsidy.longValue());
        details.put("return_shipping_charge", e.getReturnShippingCharge().longValue());
        details.put("net_amount", net.longValue());
        details.put("debt_repaid", repaid.longValue());
        details.put("trigger", trigger);
        audit.record(AuditAction.ESCROW_RELEASED, AuditActor.SYSTEM, String.valueOf(e.getOrderId()), details,
                ClientInfo.system(), true);
        events.publishEvent(new EscrowReleasedEvent(e.getId(), e.getOrderId(), orderCode, e.getVendorId(), net,
                credit == null ? null : credit.getBalanceAfter(), trigger));
        return credit;
    }
}
