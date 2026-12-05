package com.genie.promotion.stacking.application;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.order.checkout.application.CheckoutDiscountPolicy;
import com.genie.promotion.coin.application.CoinCheckoutService;
import com.genie.promotion.stacking.application.StackingModel.Applied;
import com.genie.promotion.stacking.application.StackingModel.Choice;
import com.genie.promotion.stacking.application.StackingModel.Input;
import com.genie.promotion.stacking.application.StackingModel.Result;
import com.genie.promotion.voucher.domain.Voucher;
import com.genie.promotion.voucher.domain.VoucherRepository;
import com.genie.promotion.voucher.domain.VoucherStatus;
import com.genie.promotion.voucher.domain.VoucherUsage;
import com.genie.promotion.voucher.domain.VoucherUsageRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

/**
 * Cài cổng {@link CheckoutDiscountPolicy} của checkout (UC-PRO-04, UC-PRO-10; plan C6 D1–D11) — cạnh {@code promotion →
 * order}. {@link #apply} tính bằng {@link StackingEngine} (xem trước 6.8 và đặt hàng 6.10 dùng chung); {@link #commit} chạy
 * TRONG transaction đặt hàng: khóa voucher theo id tăng dần ({@code FOR UPDATE} — tránh deadlock), kiểm lại lượt / ngân sách,
 * {@code consume}, ghi {@code voucher_usages}, trừ Điểm (FEFO).
 */
@Component
public class PromotionCheckoutPolicy implements CheckoutDiscountPolicy {

    private final CandidateLoader loader;
    private final VoucherLocks locks;
    private final VoucherRepository vouchers;
    private final VoucherUsageRepository usages;
    private final CoinCheckoutService coins;
    private final Clock clock;

    public PromotionCheckoutPolicy(CandidateLoader loader, VoucherLocks locks, VoucherRepository vouchers,
                                   VoucherUsageRepository usages, CoinCheckoutService coins, Clock clock) {
        this.loader = loader;
        this.locks = locks;
        this.vouchers = vouchers;
        this.usages = usages;
        this.coins = coins;
        this.clock = clock;
    }

    @Override
    public Discounts apply(long userId, List<ShopAmount> shops, Selection selection) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        Selection sel = selection == null ? Selection.EMPTY : selection;
        List<Long> chosen = new ArrayList<>();
        if (sel.platformVoucherId() != null) chosen.add(sel.platformVoucherId());
        if (sel.freeshipVoucherId() != null) chosen.add(sel.freeshipVoucherId());
        sel.shopVouchers().forEach(v -> chosen.add(v.voucherId()));
        CandidateLoader.Loaded data = loader.load(userId, shops, chosen, null, now);
        Input in = new Input(data.lines(), data.shops(), data.candidates(), data.coinBalance(), sel.useCoins());

        Choice best = StackingEngine.best(in);
        Choice choice = sel.auto() ? best : toChoice(sel, data.shopIdToVendor());
        Result r = StackingEngine.evaluate(in, choice);
        Result bestResult = sel.auto() ? r : StackingEngine.evaluate(in, best);
        return toDiscounts(r, bestResult, data, sel);
    }

    @Override
    public void commit(CommitRequest req) {
        Discounts d = req.discounts();
        OffsetDateTime now = OffsetDateTime.now(clock);
        Map<Long, AppliedVoucher> applied = new TreeMap<>();   // id tăng dần — thứ tự khóa cố định
        d.allVouchers().forEach(v -> applied.put(v.id(), v));
        Map<Long, Long> orderByVendor = new HashMap<>();
        req.orders().forEach(o -> orderByVendor.put(o.vendorUserId(), o.orderId()));
        Map<Long, Long> shopVoucherOrder = new HashMap<>();
        d.shops().forEach(s -> {
            if (s.shopVoucher() != null) {
                shopVoucherOrder.put(s.shopVoucher().id(), orderByVendor.get(s.vendorUserId()));
            }
        });
        if (!applied.isEmpty()) {
            Map<Long, Voucher> byId = locks.lock(applied.keySet());
            for (AppliedVoucher a : applied.values()) {
                Voucher v = byId.get(a.id());
                IneligibleReason reason = v == null ? IneligibleReason.DISABLED : commitReason(v, req.userId(), now);
                if (reason != null) {
                    throw notApplicable(a.id(), reason);
                }
                v.consume(BigDecimal.valueOf(a.discount()));   // tăng used_count, total_discount_used; hết ngân sách tự tắt
                vouchers.save(v);
                usages.save(VoucherUsage.of(v.getId(), req.userId(), req.sessionId(), shopVoucherOrder.get(v.getId()), now));
            }
        }
        if (d.coinDiscount() > 0) {
            coins.spend(req.userId(), (int) d.coinDiscount(), req.sessionId(), now);
        }
    }

    /** Kiểm lại dưới khóa: còn chạy, còn lượt, người này còn lượt (D8). */
    private IneligibleReason commitReason(Voucher v, long userId, OffsetDateTime now) {
        VoucherStatus st = v.status(now);
        if (st == VoucherStatus.DISABLED) return IneligibleReason.DISABLED;
        if (st == VoucherStatus.SCHEDULED) return IneligibleReason.NOT_STARTED;
        if (st == VoucherStatus.ENDED) {
            if (!now.isBefore(v.getValidTo())) return IneligibleReason.EXPIRED;
            return v.budgetExhausted() ? IneligibleReason.BUDGET_EXHAUSTED : IneligibleReason.OUT_OF_QUOTA;
        }
        if (v.getUsagePerUser() != null && usages.countByUserIdAndVoucherId(userId, v.getId()) >= v.getUsagePerUser()) {
            return IneligibleReason.USER_LIMIT_REACHED;
        }
        return null;
    }

    static BusinessException notApplicable(long voucherId, IneligibleReason reason) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("voucher_id", voucherId);
        details.put("reason", reason.name());
        return new BusinessException(ErrorCode.VOUCHER_NOT_APPLICABLE, reason.message(0), details);
    }

    static Choice toChoice(Selection sel, Map<Long, Long> shopIdToVendor) {
        Map<Long, Long> shop = new LinkedHashMap<>();
        for (ShopVoucher sv : sel.shopVouchers()) {
            Long vendor = shopIdToVendor.get(sv.shopId());
            if (vendor != null) {
                shop.put(vendor, sv.voucherId());
            }
        }
        return new Choice(shop, sel.platformVoucherId(), sel.freeshipVoucherId());
    }

    static Selection toSelection(Choice c, Map<Long, Long> shopIdToVendor, boolean useCoins) {
        Map<Long, Long> vendorToShop = new HashMap<>();
        shopIdToVendor.forEach((shopId, vendor) -> vendorToShop.put(vendor, shopId));
        List<ShopVoucher> shops = new ArrayList<>();
        c.shopVouchers().forEach((vendor, vid) -> {
            Long shopId = vendorToShop.get(vendor);
            if (shopId != null) {
                shops.add(new ShopVoucher(shopId, vid));
            }
        });
        return new Selection(c.platformVoucherId(), c.freeshipVoucherId(), shops, useCoins, false);
    }

    private static Discounts toDiscounts(Result r, Result best, CandidateLoader.Loaded data, Selection sel) {
        List<ShopDiscount> shops = r.shops().stream().map(s -> new ShopDiscount(s.vendorUserId(), s.shop(), s.platform(),
                s.freeship(), s.coin(), applied(s.shopVoucher(), s.shop()))).toList();
        List<LineAllocation> lines = r.lines().stream()
                .map(l -> new LineAllocation(l.cartItemId(), l.shop(), l.platform(), l.coin())).toList();
        List<Warning> warnings = new ArrayList<>();
        Set<Long> seen = new java.util.HashSet<>();
        for (StackingModel.Dropped dr : r.dropped()) {
            if (seen.add(dr.voucherId())) {
                warnings.add(new Warning(dr.voucherId(), dr.code(), dr.reason().name(), dr.reason().message(dr.missing())));
            }
        }
        long extra = Math.max(0, best.voucherTotal() - r.voucherTotal());
        BestSelection bestSel = new BestSelection(extra == 0, extra,
                toSelection(best.choice(), data.shopIdToVendor(), sel.useCoins()));
        CoinInfo coinInfo = new CoinInfo(data.coinBalance(), r.coinMax(), r.coinApplied());
        return new Discounts(true, shops, r.coinApplied(), lines, applied(r.platform(), -1), applied(r.freeship(), -1),
                bestSel, coinInfo, warnings, r.capped());
    }

    /** {@code amount < 0} = lấy số giảm của chính {@code a}. */
    private static AppliedVoucher applied(Applied a, long amount) {
        if (a == null) {
            return null;
        }
        return new AppliedVoucher(a.voucher().id(), a.voucher().code(), a.voucher().tier().name(),
                a.voucher().fundedBy() == null ? null : a.voucher().fundedBy().name(), amount < 0 ? a.discount() : amount);
    }
}
