// Cửa ký quỹ duy nhất cho mọi chuỗi (UC-PAY-05, 07; ENTITY 6.3; plan C3 D11, D12, D15, E04.02) — C4 / C5 / C8 chỉ gọi facade
package com.genie.payment.escrow.application;

import com.genie.order.checkout.application.OrderMoney;
import com.genie.payment.escrow.domain.EscrowLedger;
import com.genie.payment.escrow.domain.EscrowLedgerRepository;
import com.genie.payment.escrow.domain.EscrowStatus;
import com.genie.payment.escrow.domain.FundingSource;
import com.genie.payment.ledger.application.LedgerGroup;
import com.genie.payment.ledger.application.LedgerPoster;
import com.genie.payment.ledger.domain.FinancialEventType;
import com.genie.payment.ledger.domain.LedgerAccount;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mỗi đơn con đúng một ký quỹ ({@code escrow_ledgers.order_id} UNIQUE). Mọi hàm ghi chạy trong transaction nghiệp vụ của
 * người gọi ({@code MANDATORY}) — tiền và trạng thái đơn đổi cùng nhau (TS 4).
 */
@Component
public class EscrowFacade {

    /** Kênh tiền vào của thanh toán online — quyết định tài khoản Nợ của bút toán {@code ESCROW_IN}. */
    public enum OnlineChannel {
        /** VNPay — tiền nằm ở cổng chờ chuyển về. */
        VNPAY(LedgerAccount.GATEWAY_CLEARING),
        /** VietQR qua SePay — tiền đã vào tài khoản ngân hàng của sàn. */
        VIETQR(LedgerAccount.BANK);

        private final LedgerAccount account;

        OnlineChannel(LedgerAccount account) {
            this.account = account;
        }

        public LedgerAccount account() {
            return account;
        }
    }

    private final EscrowLedgerRepository escrows;
    private final LedgerPoster ledger;
    private final EscrowReleaser releaser;
    private final BigDecimal vnpayFeePercent;

    public EscrowFacade(EscrowLedgerRepository escrows, LedgerPoster ledger, EscrowReleaser releaser,
                        @Value("${genie.payment.vnpay.fee-percent:0}") BigDecimal vnpayFeePercent) {
        this.escrows = escrows;
        this.ledger = ledger;
        this.releaser = releaser;
        this.vnpayFeePercent = vnpayFeePercent;
    }

    /** Đơn COD vừa đặt: ký quỹ {@code PENDING_FUNDING} (tiền còn ở bưu tá / hãng — C4 đối soát). Idempotent. */
    @Transactional(propagation = Propagation.MANDATORY)
    public EscrowLedger openCod(OrderMoney m) {
        Optional<EscrowLedger> existing = escrows.findByOrderId(m.orderId());
        if (existing.isPresent()) {
            return existing.get();
        }
        EscrowAmounts a = EscrowAmounts.of(m);
        return escrows.save(base(m, a).fundingSource(FundingSource.COD_CASH).status(EscrowStatus.PENDING_FUNDING).build());
    }

    /**
     * Thanh toán online thành công cho cả phiên: mỗi đơn con một ký quỹ {@code HELD} + một nhóm bút toán {@code ESCROW_IN}
     * (Nợ kênh tiền vào = khách trả, Nợ {@code MARKETING_EXPENSE} = phần sàn tài trợ / Có {@code ESCROW_LIABILITY} = tiền
     * hàng, Có {@code SHIPPING_PAYABLE} = phí ship) — ENTITY 6.7 f. Gọi lại cho đơn đã có ký quỹ {@code HELD} → bỏ qua.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<EscrowLedger> holdOnline(List<OrderMoney> orders, OnlineChannel channel, String paymentCode,
                                         OffsetDateTime now) {
        List<EscrowLedger> out = new ArrayList<>();
        for (OrderMoney m : orders) {
            EscrowLedger e = escrows.findByOrderId(m.orderId()).orElse(null);
            if (e != null && e.getStatus() != EscrowStatus.PENDING_FUNDING) {
                out.add(e);   // đã ghi nhận (IPN cũ) — không ghi sổ lần hai
                continue;
            }
            EscrowAmounts a = EscrowAmounts.of(m);
            if (!a.balances()) {
                throw new IllegalStateException("Số tiền đơn " + m.orderCode() + " không khớp đẳng thức checkout "
                        + "(khách trả + sàn bù ≠ tiền hàng + phí ship) — không ghi ký quỹ");
            }
            if (e == null) {
                e = base(m, a).status(EscrowStatus.PENDING_FUNDING).build();
            }
            e.fund(BigDecimal.valueOf(a.fundedGross()), FundingSource.ONLINE_GATEWAY, now);
            out.add(escrows.save(e));
            ledger.post(LedgerGroup.of(m.orderCode()).order(m.orderId()).vendor(m.vendorUserId())
                    .debit(FinancialEventType.ESCROW_IN, channel.account(), a.customerPaid())
                    .debit(FinancialEventType.PLATFORM_VOUCHER, LedgerAccount.MARKETING_EXPENSE, a.platformVoucher())
                    .debit(FinancialEventType.FREESHIP_COST, LedgerAccount.MARKETING_EXPENSE, a.freeship())
                    .debit(FinancialEventType.COIN_COST, LedgerAccount.MARKETING_EXPENSE, a.coin())
                    .credit(FinancialEventType.ESCROW_IN, LedgerAccount.ESCROW_LIABILITY, a.gross())
                    .credit(FinancialEventType.ESCROW_IN, LedgerAccount.SHIPPING_PAYABLE, a.platformShippingFee())
                    .build());
            long fee = gatewayFee(channel, a.customerPaid());
            if (fee > 0) {
                ledger.post(LedgerGroup.of(paymentCode).order(m.orderId()).vendor(m.vendorUserId())
                        .debit(FinancialEventType.GATEWAY_FEE, LedgerAccount.GATEWAY_FEE_EXPENSE, fee)
                        .credit(FinancialEventType.GATEWAY_FEE, LedgerAccount.GATEWAY_CLEARING, fee).build());
            }
        }
        return out;
    }

    /**
     * Tiền thu hộ COD đã về sàn (UC-LOG-03 luồng phụ; plan C4 D16): {@code PENDING_FUNDING → HELD}; bút toán Nợ {@code BANK}
     * (thực nhận) + Nợ {@code GATEWAY_FEE_EXPENSE} (phí thu hộ hãng trừ) + phần sàn tài trợ / Có {@code ESCROW_LIABILITY}
     * + {@code SHIPPING_PAYABLE}.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void fundCod(OrderMoney m, long fee, OffsetDateTime at) {
        EscrowLedger e = escrows.lockByOrderId(m.orderId()).orElseThrow();
        EscrowAmounts a = EscrowAmounts.of(m);
        if (e.getStatus() != EscrowStatus.PENDING_FUNDING || e.getFundingSource() != FundingSource.COD_CASH
                || !a.balances() || fee < 0 || fee > a.customerPaid()) {
            throw new IllegalStateException("Ký quỹ COD đơn " + m.orderCode() + " không nạp được ("
                    + e.getStatus() + ")");
        }
        e.fund(BigDecimal.valueOf(a.fundedGross()), FundingSource.COD_CASH, at);
        ledger.post(LedgerGroup.of(m.orderCode()).order(m.orderId()).vendor(m.vendorUserId())
                .debit(FinancialEventType.ESCROW_IN, LedgerAccount.BANK, a.customerPaid() - fee)
                .debit(FinancialEventType.GATEWAY_FEE, LedgerAccount.GATEWAY_FEE_EXPENSE, fee)
                .debit(FinancialEventType.PLATFORM_VOUCHER, LedgerAccount.MARKETING_EXPENSE, a.platformVoucher())
                .debit(FinancialEventType.FREESHIP_COST, LedgerAccount.MARKETING_EXPENSE, a.freeship())
                .debit(FinancialEventType.COIN_COST, LedgerAccount.MARKETING_EXPENSE, a.coin())
                .credit(FinancialEventType.ESCROW_IN, LedgerAccount.ESCROW_LIABILITY, a.gross())
                .credit(FinancialEventType.ESCROW_IN, LedgerAccount.SHIPPING_PAYABLE, a.platformShippingFee()).build());
    }

    /**
     * Hàng COD hoàn về shop (plan C4 D12): đóng ký quỹ chưa thu + bút toán phí ship 2 chiều sàn chịu
     * ({@code FREESHIP_COST}). Ký quỹ không phải COD chờ nạp → bỏ qua (đơn online do C8 hoàn).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void closeUncollected(long orderId) {
        escrows.lockByOrderId(orderId).filter(EscrowFacade::uncollectedCod).ifPresent(e -> {
            e.closeUnfunded();
            long fee = e.getPlatformShippingFee().longValueExact() * 2;
            if (fee > 0) {
                ledger.post(LedgerGroup.of(escrows.orderCodeOf(orderId).orElseThrow()).order(orderId)
                        .debit(FinancialEventType.FREESHIP_COST, LedgerAccount.MARKETING_EXPENSE, fee)
                        .credit(FinancialEventType.FREESHIP_COST, LedgerAccount.SHIPPING_PAYABLE, fee).build());
            }
        });
    }

    private static boolean uncollectedCod(EscrowLedger e) {
        return e.getFundingSource() == FundingSource.COD_CASH && e.getStatus() == EscrowStatus.PENDING_FUNDING;
    }

    /** Đơn đã giao: đặt mốc giải ngân {@code deliveredAt + 7 ngày} (UC-LOG-03 b5 — C4 gọi). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void scheduleRelease(long orderId, OffsetDateTime deliveredAt) {
        escrows.lockByOrderId(orderId).ifPresent(e -> {
            if (e.getStatus() != EscrowStatus.RELEASED && e.getStatus() != EscrowStatus.REFUNDED) {
                e.scheduleRelease(deliveredAt);
                escrows.save(e);
            }
        });
    }

    /**
     * Giải ngân ngay (UC-ORD-11 khách bấm "Đã nhận hàng", UC-ORD-12 b3 — C5 gọi trong transaction chuyển đơn sang
     * {@code COMPLETED}): khóa ký quỹ của đơn (CHỜ nếu cron đang giữ), chỉ giải ngân khi còn {@code HELD} và đủ tiền — khách
     * đã xác nhận nên không chờ hết 7 ngày ({@code release_eligible_at} kéo về {@code now}). {@code FROZEN / DISPUTED /
     * PENDING_FUNDING / RELEASED} → {@code false}, không đổi gì. Người gọi bảo đảm đơn đã {@code COMPLETED}.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean releaseNow(long orderId, OffsetDateTime now) {
        EscrowLedger e = escrows.lockByOrderId(orderId).orElse(null);
        if (e == null || e.getStatus() != EscrowStatus.HELD || !e.isFullyFunded()) {
            return false;
        }
        if (e.getReleaseEligibleAt() == null || e.getReleaseEligibleAt().isAfter(now)) {
            e.setReleaseEligibleAt(now);
        }
        releaser.release(e, now, "BUYER_CONFIRMED");
        return true;
    }

    /**
     * Đơn COD bị hủy trước khi thu tiền (UC-ORD-10; plan C5 Q10): ký quỹ {@code PENDING_FUNDING} chưa nhận đồng nào →
     * {@code REFUNDED}, không bút toán. Không có ký quỹ / đã đóng / đã có tiền → không làm gì ({@code false}).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean closeUnfunded(long orderId) {
        EscrowLedger e = escrows.lockByOrderId(orderId).orElse(null);
        if (e == null || e.getStatus() != EscrowStatus.PENDING_FUNDING || e.getGatewayFundedAmount().signum() > 0
                || e.getCodFundedAmount().signum() > 0) {
            return false;
        }
        e.closeUnfunded();
        escrows.save(e);
        return true;
    }

    /** Trạng thái ký quỹ của đơn ({@code PENDING_FUNDING / HELD / …}) — rỗng khi chưa có. */
    @Transactional(readOnly = true)
    public Optional<String> statusOf(long orderId) {
        return escrows.findByOrderId(orderId).map(e -> e.getStatus().name());
    }

    private long gatewayFee(OnlineChannel channel, long amount) {
        if (channel != OnlineChannel.VNPAY || vnpayFeePercent.signum() <= 0) {
            return 0;
        }
        return BigDecimal.valueOf(amount).multiply(vnpayFeePercent).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
                .longValueExact();
    }

    private static EscrowLedger.EscrowLedgerBuilder base(OrderMoney m, EscrowAmounts a) {
        return EscrowLedger.builder().orderId(m.orderId()).vendorId(m.vendorUserId())
                .grossAmount(BigDecimal.valueOf(a.gross())).commissionFee(BigDecimal.valueOf(a.commission()))
                .platformShippingFee(BigDecimal.valueOf(a.platformShippingFee()))
                .shopShippingSubsidy(BigDecimal.valueOf(a.shopShippingSubsidy()))
                .netAmount(BigDecimal.valueOf(a.net()));
    }
}
