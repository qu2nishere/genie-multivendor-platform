// Cửa ký quỹ duy nhất cho mọi chuỗi (UC-PAY-05, 07; ENTITY 6.3; plan C3 D11, D12, D15, E04.02) — C4 / C5 / C8 chỉ gọi facade
package com.genie.payment.escrow.application;

import com.genie.common.audit.AuditAction;
import com.genie.common.audit.AuditActor;
import com.genie.common.audit.AuditLogger;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.security.ClientInfo;
import com.genie.notification.admin.application.AdminInboxFacade;
import com.genie.notification.admin.application.StaffAlertKind;
import com.genie.order.checkout.application.OrderMoney;
import com.genie.payment.claim.application.CarrierClaimFacade;
import com.genie.payment.claim.domain.CarrierClaimKind;
import com.genie.payment.escrow.domain.EscrowLedger;
import com.genie.payment.escrow.domain.EscrowLedgerRepository;
import com.genie.payment.escrow.domain.EscrowStatus;
import com.genie.payment.escrow.domain.FundingSource;
import com.genie.payment.event.EscrowUnfrozenEvent;
import com.genie.payment.ledger.application.LedgerGroup;
import com.genie.payment.ledger.application.LedgerPoster;
import com.genie.payment.ledger.domain.FinancialEventType;
import com.genie.payment.ledger.domain.LedgerAccount;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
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

    /** Lý do giải ngân mà shop được quyền nhận tiền dù đơn không bao giờ {@code COMPLETED} (V42; policy 9.3, 10.6). */
    static final Set<String> ENTITLING_TRIGGERS = Set.of("CARRIER_FAULT", "RETURN_CLOSED", "CARRIER_LOST");

    private final EscrowLedgerRepository escrows;
    private final LedgerPoster ledger;
    private final EscrowReleaser releaser;
    private final ShippingCostLedger shippingCosts;
    private final AuditLogger audit;
    private final AdminInboxFacade staff;
    private final ApplicationEventPublisher events;
    private final CarrierClaimFacade claims;
    private final BigDecimal vnpayFeePercent;

    public EscrowFacade(EscrowLedgerRepository escrows, LedgerPoster ledger, EscrowReleaser releaser,
                        ShippingCostLedger shippingCosts, AuditLogger audit, AdminInboxFacade staff,
                        ApplicationEventPublisher events, CarrierClaimFacade claims,
                        @Value("${genie.payment.vnpay.fee-percent:0}") BigDecimal vnpayFeePercent) {
        this.escrows = escrows;
        this.ledger = ledger;
        this.releaser = releaser;
        this.shippingCosts = shippingCosts;
        this.audit = audit;
        this.staff = staff;
        this.events = events;
        this.claims = claims;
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
        // plan C8 D23: đơn đang trả hàng (ký quỹ DISPUTED / FROZEN chưa nhận đồng nào) vẫn nạp được — fund() chỉ đổi sang
        // HELD khi đang PENDING_FUNDING nên ký quỹ giữ nguyên DISPUTED / FROZEN tới khi yêu cầu trả hàng đóng
        boolean awaiting = e.getStatus() == EscrowStatus.PENDING_FUNDING
                || ((e.getStatus() == EscrowStatus.DISPUTED || e.getStatus() == EscrowStatus.FROZEN) && e.isUnfunded());
        if (!awaiting || e.getFundingSource() != FundingSource.COD_CASH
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
     * Hàng COD hoàn về shop (plan C4 D12): đóng ký quỹ chưa thu + bút toán phí thật của mọi lượt vận chuyển, sàn chịu
     * ({@code FREESHIP_COST} — kể cả đơn shop tự miễn ship, vì shop chưa nhận đồng nào; policy 10.3). Ký quỹ không phải COD chờ nạp → bỏ qua (đơn online do C8 hoàn).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void closeUncollected(long orderId) {
        escrows.lockByOrderId(orderId).filter(EscrowFacade::uncollectedCod).ifPresent(e -> {
            e.closeUnfunded();
            shippingCosts.settle(e, escrows.orderCodeOf(orderId).orElseThrow(), true);
        });
    }

    /**
     * Phí vận đơn giao lại do shop chịu (plan 2026-12-18) — trừ vào tiền shop nhận khi giải ngân. Ghi ở mọi trạng thái còn
     * mở, kể cả {@code DISPUTED / FROZEN} (plan sửa sổ cái L01.06); ký quỹ đã đóng → báo nhân viên thu tay.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void chargeShopShipping(long orderId, long fee) {
        escrows.lockByOrderId(orderId).ifPresent(e -> {
            if (!e.isClosed()) {
                e.addShopShippingCharge(BigDecimal.valueOf(fee));
                escrows.save(e);
            } else if (fee > 0) {
                String code = escrows.orderCodeOf(orderId).orElse("#" + orderId);
                staff.raise(StaffAlertKind.SYSTEM_ALERT, "Phí giao lại chưa thu được " + code,
                        "Ký quỹ đơn " + code + " đã " + e.getStatus() + " nên không trừ được " + fee
                                + "đ phí giao lại shop phải chịu. Kiểm tra và thu tay nếu cần.", "/admin/ledger");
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
        return releaseNow(orderId, now, "BUYER_CONFIRMED");
    }

    /**
     * Như {@link #releaseNow(long, OffsetDateTime)} với lý do ghi nhật ký riêng (C8: {@code CARRIER_FAULT}, {@code PARTIAL_REFUND_DUE}).
     * Lý do thuộc {@link #ENTITLING_TRIGGERS} (đơn không bao giờ {@code COMPLETED}): ghi quyền nhận tiền của shop
     * ({@code vendor_entitled_at}) <b>trước</b> khi thử — ký quỹ đang {@code FROZEN} thì job giải ngân làm sau khi gỡ (V42).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean releaseNow(long orderId, OffsetDateTime now, String trigger) {
        EscrowLedger e = escrows.lockByOrderId(orderId).orElse(null);
        if (e != null && ENTITLING_TRIGGERS.contains(trigger)) {
            e.entitleVendor(now);
            escrows.save(e);
        }
        if (e == null || e.getStatus() != EscrowStatus.HELD || !e.isFullyFunded()) {
            return false;
        }
        if (e.getReleaseEligibleAt() == null || e.getReleaseEligibleAt().isAfter(now)) {
            e.setReleaseEligibleAt(now);
        }
        releaser.release(e, now, trigger);
        return true;
    }

    // ===== C8 — trả hàng, hoàn tiền, phong tỏa (UC-SUP-01…04; plan C8 D5, D8, D12, D13, D14, D23) =====

    /** Ký quỹ nhìn từ module support. */
    public record EscrowSnapshot(long id, long orderId, String status, boolean funded, long grossAmount,
                                 long commissionFee, long netAmount) {
    }

    /** Đơn của một ký quỹ (để người gọi khóa đơn trước — thứ tự khóa đơn → ký quỹ). */
    @Transactional(readOnly = true)
    public Optional<Long> orderIdOf(long escrowId) {
        return escrows.findById(escrowId).map(EscrowLedger::getOrderId);
    }

    /** Đơn có lệnh hoàn đang chạy — giao diện khóa nút phong tỏa (policy 9.3). */
    @Transactional(readOnly = true)
    public boolean refundInFlight(long orderId) {
        return escrows.hasRefundInFlight(orderId);
    }

    @Transactional(readOnly = true)
    public Optional<EscrowSnapshot> snapshot(long orderId) {
        return escrows.findByOrderId(orderId).map(EscrowFacade::snapshotOf);
    }

    /**
     * Ảnh chụp sau khi <b>khóa</b> dòng ký quỹ tới hết transaction của người gọi (mở lệnh hoàn — plan sửa sổ cái L01.04):
     * phong tỏa và mở lệnh hoàn cùng khóa một dòng nên không lọt qua nhau.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<EscrowSnapshot> lockSnapshot(long orderId) {
        return escrows.lockByOrderId(orderId).map(EscrowFacade::snapshotOf);
    }

    /**
     * Khách mở yêu cầu trả hàng (D5; ENTITY 8.1): {@code HELD / PENDING_FUNDING → DISPUTED} (chặn giải ngân); đang
     * {@code DISPUTED} → giữ nguyên; đang {@code FROZEN} → nhớ {@code DISPUTED} để gỡ phong tỏa thì về tranh chấp.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void dispute(long orderId) {
        EscrowLedger e = escrows.lockByOrderId(orderId)
                .orElseThrow(() -> new IllegalStateException("Đơn " + orderId + " chưa có ký quỹ"));
        switch (e.getStatus()) {
            case HELD, PENDING_FUNDING -> e.dispute();
            case FROZEN -> e.disputeWhileFrozen();
            case DISPUTED -> {
                return;
            }
            default -> throw new IllegalStateException("Ký quỹ đơn " + orderId + " đã " + e.getStatus());
        }
        escrows.save(e);
    }

    /** Yêu cầu trả hàng đóng không hoàn tiền (D8): {@code DISPUTED → HELD} (hoặc {@code PENDING_FUNDING} nếu COD chưa nộp). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void releaseDisputeHold(long orderId) {
        escrows.lockByOrderId(orderId).ifPresent(e -> {
            if (e.getStatus() == EscrowStatus.FROZEN) {
                e.releaseDisputeHoldWhileFrozen();
            } else {
                e.releaseDisputeHold();
            }
            escrows.save(e);
        });
    }

    /** Vì sao hoàn — quyết định cách ghi phí ship (policy 10.3, 11.4; plan 2026-12-22 P06.02). */
    public enum RefundKind {
        /** Hủy khi chưa bàn giao cho hãng: không phát sinh ship, xóa khoản nợ hãng đã ghi lúc tiền vào. */
        CANCELLED_BEFORE_SHIP,
        /** Giao thất bại, hàng về shop, không giao lại: sàn chịu mọi lượt vận chuyển. */
        DELIVERY_FAILED,
        /** Khách trả hàng sau khi nhận. */
        RETURN
    }

    /**
     * Số liệu một lần hoàn (plan C8 D3, D12) — đơn vị VND nguyên.
     *
     * @param kind             lý do hoàn, xem {@link RefundKind}
     * @param refundGross      phần tiền hàng ({@code gross}) rút khỏi ký quỹ
     * @param refundCommission hoa hồng của các dòng bị trả (bỏ khỏi ký quỹ — hoa hồng chỉ ghi nhận khi giải ngân)
     * @param platformShare    voucher sàn đã phân bổ cho phần trả (đảo chi phí marketing)
     * @param coinShare        Điểm đã phân bổ cho phần trả (khách nhận lại Điểm, đảo chi phí Điểm)
     * @param shippingCash     phí ship khách đã trả được hoàn (sàn chịu — vẫn nợ hãng)
     * @param vendorCharge     phí ship trả hàng shop phải chịu của lần này ({@link #returnCharge}); 0 khi không phải lỗi shop
     * @param cash             tiền hoàn cho khách = {@code refundGross − platformShare − coinShare + shippingCash}
     * @param channel          kênh tiền ra: {@code VNPAY} ({@code GATEWAY_CLEARING}) hoặc {@code VIETQR} = chuyển khoản từ
     *                         tài khoản ngân hàng của sàn ({@code BANK} — cả đơn COD)
     */
    public record RefundPosting(long orderId, String reference, RefundKind kind, long refundGross, long refundCommission,
                                long platformShare, long coinShare, long shippingCash, long cash, long vendorCharge,
                                OnlineChannel channel) {

        public RefundPosting {
            if (vendorCharge < 0 || refundGross < 0 || refundCommission < 0 || platformShare < 0 || coinShare < 0 || shippingCash < 0
                    || cash < 0) {
                throw new IllegalArgumentException("Số liệu hoàn không được âm");
            }
            if (refundGross - platformShare - coinShare + shippingCash != cash) {
                throw new IllegalArgumentException("Tiền hoàn " + cash + " ≠ tiền hàng " + refundGross + " − voucher sàn "
                        + platformShare + " − Điểm " + coinShare + " + ship " + shippingCash);
            }
            java.util.Objects.requireNonNull(channel, "channel");
            java.util.Objects.requireNonNull(kind, "kind");
        }
    }

    /**
     * Ghi nhận một lần hoàn xong (D12; ENTITY 8.1 dòng {@code APPROVED → REFUNDED}): rút hết tiền hàng → ký quỹ
     * {@code REFUNDED}; còn lại → {@code applyPartialRefund} + {@code releaseDisputeHold} ({@code HELD}, giải ngân
     * {@code netAmount} mới). Bút toán {@code REFUND}: Nợ {@code ESCROW_LIABILITY} (tiền hàng) + Nợ {@code MARKETING_EXPENSE}
     * (ship hoàn) / Có {@code MARKETING_EXPENSE} (đảo voucher sàn + Điểm) + Có kênh tiền ra (tiền khách nhận). Hủy trước khi
     * giao: Nợ {@code SHIPPING_PAYABLE} cả phí ship thay cho phần ship hoàn, đảo luôn Freeship Voucher. Trả trạng thái
     * ký quỹ sau khi ghi. Ký quỹ đã đóng → {@code IllegalStateException}.
     *
     * <p><b>Tiền đã ra thì sổ phải ghi được</b> (policy 9.3; plan sửa sổ cái L01.05): ký quỹ đang {@code FROZEN} vẫn ghi —
     * hoàn hết thì đóng {@code REFUNDED}; một phần thì giảm số tiền, giữ {@code FROZEN} và nhớ {@code HELD} để gỡ phong tỏa
     * là giải ngân được; ghi nhật ký {@code ESCROW_REFUNDED_WHILE_FROZEN} + báo nhân viên.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public String refund(RefundPosting p) {
        EscrowLedger e = escrows.lockByOrderId(p.orderId())
                .orElseThrow(() -> new IllegalStateException("Đơn " + p.orderId() + " chưa có ký quỹ"));
        boolean frozen = e.getStatus() == EscrowStatus.FROZEN;
        if (e.getStatus() != EscrowStatus.DISPUTED && e.getStatus() != EscrowStatus.HELD && !frozen) {
            throw new IllegalStateException("Ký quỹ đơn " + p.orderId() + " đang " + e.getStatus() + " — không hoàn được");
        }
        BigDecimal gross = BigDecimal.valueOf(p.refundGross());
        int cmp = gross.compareTo(e.getGrossAmount());
        if (cmp > 0) {
            throw new IllegalStateException("Tiền hàng hoàn " + gross + " vượt phần còn trong ký quỹ " + e.getGrossAmount());
        }
        e.addReturnShippingCharge(BigDecimal.valueOf(p.vendorCharge()));
        if (cmp == 0) {
            e.markRefunded();
        } else if (gross.signum() > 0) {
            e.applyPartialRefund(gross, BigDecimal.valueOf(Math.min(p.refundCommission(),
                    e.getCommissionFee().longValueExact())));
            closeDispute(e);
        } else {
            closeDispute(e);   // chỉ hoàn phí ship (không xảy ra với D3) — vẫn đóng tranh chấp
        }
        escrows.save(e);
        if (frozen) {
            reportFrozenRefund(e, p);
        }
        boolean neverShipped = p.kind() == RefundKind.CANCELLED_BEFORE_SHIP;
        long shippingFee = e.getPlatformShippingFee().longValueExact();
        if (neverShipped && (cmp != 0 || p.shippingCash() > shippingFee)) {
            throw new IllegalStateException("Hủy đơn " + p.orderId() + " phải hoàn cả đơn, ship hoàn " + p.shippingCash()
                    + " không vượt phí ship " + shippingFee);
        }
        ledger.post(LedgerGroup.of(p.reference()).order(p.orderId()).vendor(e.getVendorId())
                .debit(FinancialEventType.REFUND, LedgerAccount.ESCROW_LIABILITY, p.refundGross())
                .debit(FinancialEventType.REFUND, LedgerAccount.MARKETING_EXPENSE, neverShipped ? 0 : p.shippingCash())
                .debit(FinancialEventType.REFUND, LedgerAccount.SHIPPING_PAYABLE, neverShipped ? shippingFee : 0)
                .credit(FinancialEventType.REFUND, LedgerAccount.MARKETING_EXPENSE, p.platformShare() + p.coinShare()
                        + (neverShipped ? shippingFee - p.shippingCash() : 0))
                .credit(FinancialEventType.REFUND, p.channel().account(), p.cash())
                .build());
        if (cmp == 0 && !neverShipped) {
            String orderCode = escrows.orderCodeOf(p.orderId()).orElse(p.reference());
            shippingCosts.chargeVendor(e, orderCode, BigDecimal.ZERO);   // tiền hàng đã hoàn hết → thu từ ví / ghi nợ
            shippingCosts.settle(e, orderCode, p.kind() == RefundKind.DELIVERY_FAILED);
        }
        return e.getStatus().name();
    }

    /** Đóng tranh chấp sau lần hoàn: đang phong tỏa thì chỉ đổi trạng thái sẽ về khi gỡ. */
    private static void closeDispute(EscrowLedger e) {
        if (e.getStatus() == EscrowStatus.FROZEN) {
            e.closeDisputeWhileFrozen();
        } else {
            e.releaseDisputeHold();
        }
    }

    private void reportFrozenRefund(EscrowLedger e, RefundPosting p) {
        String code = escrows.orderCodeOf(p.orderId()).orElse(p.reference());
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("order_code", code);
        details.put("refund_code", p.reference());
        details.put("cash", p.cash());
        details.put("refund_gross", p.refundGross());
        details.put("escrow_status", e.getStatus().name());
        details.put("status_after_unfreeze", e.getStatusBeforeFreeze() == null ? null : e.getStatusBeforeFreeze().name());
        audit.record(AuditAction.ESCROW_REFUNDED_WHILE_FROZEN, AuditActor.SYSTEM, String.valueOf(e.getId()), details,
                ClientInfo.system(), true);
        staff.raise(StaffAlertKind.SYSTEM_ALERT, "Đã ghi sổ hoàn tiền khi tiền đang bị phong tỏa",
                "Tiền hoàn " + p.reference() + " (" + p.cash() + "đ) của đơn " + code + " đã ra trong lúc tiền của đơn bị phong tỏa. "
                        + "Hệ thống đã ghi sổ; " + (e.getStatus() == EscrowStatus.REFUNDED ? "đơn không còn tiền đang giữ."
                        : "phần còn lại vẫn phong tỏa, gỡ phong tỏa thì shop mới nhận được."), "/admin/disputes");
    }

    /** Tiền ship shop phải chịu cho một lần trả hàng do lỗi của shop (policy 11.4). */
    public record ReturnCharge(long returnFee, long outboundFee) {

        public static final ReturnCharge NONE = new ReturnCharge(0, 0);

        public long total() {
            return returnFee + outboundFee;
        }
    }

    /**
     * Chiều về: theo vận đơn trả hàng ({@code withReturn = false} khi không gửi lại hàng → 0). Chiều đi: chỉ khi lần này trả
     * hết đơn, thu toàn bộ phí hãng của các lượt giao; phần shop tự miễn ship còn được trừ trong ký quỹ thì không thu hai lần.
     */
    @Transactional(readOnly = true)
    public ReturnCharge returnCharge(long orderId, long refundRequestId, boolean withReturn, boolean wholeOrder,
                                     long refundGross) {
        EscrowLedger e = escrows.findByOrderId(orderId).orElse(null);
        if (e == null) {
            return ReturnCharge.NONE;
        }
        BigDecimal back = withReturn ? shippingCosts.returnLegFee(e, refundRequestId) : BigDecimal.ZERO;
        BigDecimal out = BigDecimal.ZERO;
        if (wholeOrder) {
            boolean emptiesEscrow = e.getGrossAmount().compareTo(BigDecimal.valueOf(refundGross)) == 0;
            out = shippingCosts.outboundFees(e)
                    .subtract(emptiesEscrow ? BigDecimal.ZERO : e.getShopShippingSubsidy()).max(BigDecimal.ZERO);
        }
        return new ReturnCharge(back.longValueExact(), out.longValueExact());
    }

    /**
     * Lỗi hãng vận chuyển (D14 {@code CARRIER_FAULT}, thất lạc — policy 10.6): sàn ứng tiền hoàn khách — Nợ
     * {@code CARRIER_CLAIM_RECEIVABLE} / Có kênh tiền ra; ký quỹ không bị rút (shop vẫn được giải ngân đủ). Cùng transaction
     * cộng vào khoản đòi hãng ({@code carrier_claims}, V43) để mỗi đồng phải đòi đều có chứng từ.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void advanceCarrierClaim(long orderId, String reference, long cash, OnlineChannel channel,
                                    ClaimKind kind, Long refundRequestId) {
        EscrowLedger e = escrows.findByOrderId(orderId).orElseThrow();
        ledger.post(LedgerGroup.of(reference).order(orderId).vendor(e.getVendorId())
                .debit(FinancialEventType.REFUND, LedgerAccount.CARRIER_CLAIM_RECEIVABLE, cash)
                .credit(FinancialEventType.REFUND, channel.account(), cash).build());
        claims.addAdvance(orderId, refundRequestId, CarrierClaimKind.valueOf(kind.name()), cash);
    }

    /** Vì sao sàn ứng tiền thay hãng — chọn khoản đòi để cộng (module khác không chạm {@code payment..domain}). */
    public enum ClaimKind {
        /** Hãng làm mất kiện khi đi giao (policy 10.6). */
        LOST_OUTBOUND,
        /** Hãng làm mất hàng khách trả trên đường về shop (policy 10.6). */
        LOST_RETURN,
        /** Hàng vỡ khi khách nhận, sàn kết luận lỗi hãng (plan C8 D14). */
        DELIVERED_DAMAGED
    }

    /**
     * Đơn COD bị hãng làm mất, nhân viên đã xác nhận (policy 10.6; plan sửa sổ cái L03.07): khách chưa trả nên sàn nạp ký quỹ
     * bằng khoản đòi hãng — Nợ {@code CARRIER_CLAIM_RECEIVABLE} = khách lẽ ra trả + Nợ {@code MARKETING_EXPENSE} = phần sàn tài
     * trợ / Có {@code ESCROW_LIABILITY} + {@code SHIPPING_PAYABLE}. Ký quỹ chờ nạp → {@code HELD} (shop được giải ngân ngay).
     * Đối soát COD về sau không nạp lần hai vì ký quỹ đã có tiền.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void fundByCarrierClaim(OrderMoney m, OffsetDateTime at) {
        EscrowLedger e = escrows.lockByOrderId(m.orderId()).orElseThrow();
        EscrowAmounts a = EscrowAmounts.of(m);
        if (e.getFundingSource() != null && e.getFundingSource() != FundingSource.COD_CASH || !e.isUnfunded()
                || e.isClosed() || !a.balances()) {
            throw new IllegalStateException("Ký quỹ đơn " + m.orderCode() + " không nạp bằng khoản đòi hãng được ("
                    + e.getStatus() + ")");
        }
        e.fund(BigDecimal.valueOf(a.fundedGross()), FundingSource.COD_CASH, at);   // MVP: một nguồn / đơn — tiền do sàn ứng
        escrows.save(e);
        ledger.post(LedgerGroup.of(m.orderCode()).order(m.orderId()).vendor(m.vendorUserId())
                .debit(FinancialEventType.ESCROW_IN, LedgerAccount.CARRIER_CLAIM_RECEIVABLE, a.customerPaid())
                .debit(FinancialEventType.PLATFORM_VOUCHER, LedgerAccount.MARKETING_EXPENSE, a.platformVoucher())
                .debit(FinancialEventType.FREESHIP_COST, LedgerAccount.MARKETING_EXPENSE, a.freeship())
                .debit(FinancialEventType.COIN_COST, LedgerAccount.MARKETING_EXPENSE, a.coin())
                .credit(FinancialEventType.ESCROW_IN, LedgerAccount.ESCROW_LIABILITY, a.gross())
                .credit(FinancialEventType.ESCROW_IN, LedgerAccount.SHIPPING_PAYABLE, a.platformShippingFee()).build());
        claims.addAdvance(m.orderId(), null, CarrierClaimKind.LOST_OUTBOUND, a.customerPaid());
    }

    /**
     * Admin phong tỏa (D13): đã {@code RELEASED / REFUNDED} → {@code 409 GNE-PAY-4093}. Đơn có lệnh hoàn đang chạy →
     * {@code 409 GNE-PAY-4095} (policy 9.3 — S1): lúc đó ký quỹ đã {@code DISPUTED}, phong tỏa không bảo vệ thêm gì mà chỉ
     * làm tiền ra không ghi được. Khóa dòng ký quỹ trước khi kiểm, cùng khóa với lúc mở lệnh hoàn ({@link #lockSnapshot}).
     * Trả ảnh chụp sau khi khóa.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<EscrowSnapshot> freeze(long escrowId) {
        EscrowLedger e = escrows.lockById(escrowId).orElse(null);
        if (e == null) {
            return Optional.empty();
        }
        if (e.isClosed()) {
            throw new BusinessException(ErrorCode.ESCROW_CLOSED);
        }
        if (e.getStatus() != EscrowStatus.FROZEN && escrows.hasRefundInFlight(e.getOrderId())) {
            throw new BusinessException(ErrorCode.ESCROW_REFUND_IN_PROGRESS);
        }
        e.freeze();
        escrows.save(e);
        return Optional.of(snapshotOf(e));
    }

    /** Gỡ phong tỏa (D13) → trạng thái đã nhớ. Không bị phong tỏa → giữ nguyên. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<EscrowSnapshot> unfreeze(long escrowId) {
        EscrowLedger e = escrows.lockById(escrowId).orElse(null);
        if (e == null) {
            return Optional.empty();
        }
        if (e.getStatus() == EscrowStatus.FROZEN) {
            e.unfreeze();
            escrows.save(e);
            events.publishEvent(new EscrowUnfrozenEvent(e.getId(), e.getOrderId()));
        }
        return Optional.of(snapshotOf(e));
    }

    private static EscrowSnapshot snapshotOf(EscrowLedger e) {
        return new EscrowSnapshot(e.getId(), e.getOrderId(), e.getStatus().name(), !e.isUnfunded(),
                e.getGrossAmount().longValueExact(), e.getCommissionFee().longValueExact(),
                e.getNetAmount().longValueExact());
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
