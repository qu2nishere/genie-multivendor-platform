package com.genie.promotion.stacking.application;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import com.genie.order.checkout.application.CheckoutDiscountPolicy.ShopAmount;
import com.genie.order.checkout.application.CheckoutPricer;
import com.genie.promotion.stacking.application.StackingModel.Candidate;
import com.genie.promotion.stacking.application.StackingModel.Choice;
import com.genie.promotion.stacking.application.StackingModel.Input;
import com.genie.promotion.stacking.application.StackingModel.Result;
import com.genie.promotion.voucher.application.VoucherView;
import com.genie.promotion.voucher.application.VoucherViews;
import com.genie.promotion.voucher.domain.Voucher;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Voucher Picker (API 6.9 — UC-PRO-03, UC-PRO-04; plan C6 D7): danh sách mã cho modal "Chọn Voucher Genie" (sàn + freeship)
 * hoặc "Chọn Voucher của Shop", mỗi mã kèm dùng được không, lý do, số giảm ước tính nếu thay vào bộ đang chọn, có phải mã
 * của bộ tốt nhất không. {@code code} → chỉ trả mã đó (kể cả chưa lưu) để "Áp dụng" — không có → {@code 404 GNE-VCH-4041}.
 */
@Service
public class VoucherPickerService {

    private final CheckoutPricer pricer;
    private final CandidateLoader loader;
    private final VoucherViews views;
    private final Clock clock;

    public VoucherPickerService(CheckoutPricer pricer, CandidateLoader loader, VoucherViews views, Clock clock) {
        this.pricer = pricer;
        this.loader = loader;
        this.views = views;
        this.clock = clock;
    }

    /** Lựa chọn hiện tại (cùng hình dạng {@code vouchers} của 6.8). {@code shopVouchers}: {@code shop_id → voucher_id}. */
    public record Current(Long platformVoucherId, Long freeshipVoucherId, Map<Long, Long> shopVouchers) {
    }

    /** Một dòng của Picker. */
    public record Option(VoucherView voucher, boolean isEligible, String ineligibleReason, String ineligibleMessage,
                         long estimatedDiscount, boolean isBest, boolean isSelected) {
    }

    @Transactional(readOnly = true)
    public List<Option> list(long userId, List<Long> cartItemIds, Long addressId, String scope, Long shopId,
                             Current current, String code) {
        String sc = scope == null || scope.isBlank() ? "PLATFORM" : scope.trim().toUpperCase(Locale.ROOT);
        boolean byCode = code != null && !code.isBlank();
        if (!byCode && !sc.equals("PLATFORM") && !sc.equals("SHOP")) {
            throw InvalidRequestException.of("scope", "INVALID", scope, "scope ∈ PLATFORM, SHOP.");
        }
        if (!byCode && sc.equals("SHOP") && shopId == null) {
            throw InvalidRequestException.of("shop_id", "REQUIRED", null, "Chọn shop để xem voucher của shop.");
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<ShopAmount> shops = pricer.amounts(userId, cartItemIds, addressId);
        List<Long> extra = new ArrayList<>();
        if (current != null) {
            if (current.platformVoucherId() != null) extra.add(current.platformVoucherId());
            if (current.freeshipVoucherId() != null) extra.add(current.freeshipVoucherId());
            if (current.shopVouchers() != null) extra.addAll(current.shopVouchers().values());
        }
        CandidateLoader.Loaded data = loader.load(userId, shops, extra, byCode ? code : null, now);
        Input in = new Input(data.lines(), data.shops(), data.candidates(), data.coinBalance(), false);
        Choice best = StackingEngine.best(in);
        Choice cur = current == null ? best : toChoice(current, data.shopIdToVendor());
        Long vendorOfShop = shopId == null ? null : data.shopIdToVendor().get(shopId);

        List<Candidate> pool;
        if (byCode) {
            String wanted = code.trim().toUpperCase(Locale.ROOT);
            pool = data.candidates().stream().filter(c -> c.code().equalsIgnoreCase(wanted)).toList();
            if (pool.isEmpty()) {
                throw new BusinessException(ErrorCode.VOUCHER_NOT_FOUND);
            }
        } else {
            pool = data.candidates().stream().filter(c -> sc.equals("SHOP")
                            ? c.tier() == Tier.SHOP && vendorOfShop != null && vendorOfShop.equals(c.vendorUserId())
                            : c.tier() != Tier.SHOP)
                    .filter(c -> visible(c)).toList();
        }

        List<Option> out = new ArrayList<>();
        for (Candidate c : pool) {
            Voucher v = data.vouchersById().get(c.id());
            if (v == null) {
                continue;
            }
            long vendor = c.vendorUserId() == null ? 0 : c.vendorUserId();
            IneligibleReason reason = c.blocked();
            long missing = 0;
            long estimate = 0;
            if (reason == null) {
                Optional<Long> est = StackingEngine.estimate(in, cur, c, vendor);
                if (est.isPresent()) {
                    estimate = est.get();
                } else {
                    StackingModel.Dropped d = dropReason(in, cur, c, vendor);
                    reason = d == null ? IneligibleReason.NO_MATCHING_ITEMS : d.reason();
                    missing = d == null ? 0 : d.missing();
                }
            }
            out.add(new Option(views.of(v, now, userId), reason == null, reason == null ? null : reason.name(),
                    reason == null ? null : reason.message(missing), estimate, isIn(best, c), isIn(cur, c)));
        }
        out.sort(Comparator.comparing((Option o) -> !o.isEligible())
                .thenComparing(Comparator.comparingLong(Option::estimatedDiscount).reversed()));
        return out;
    }

    /** Mã trong Kho thì luôn hiện (kể cả không dùng được); mã công khai chưa lưu chỉ hiện khi đang chạy / sắp chạy. */
    private static boolean visible(Candidate c) {
        if (c.saved()) {
            return true;
        }
        return c.blocked() == null || c.blocked() == IneligibleReason.NOT_STARTED
                || c.blocked() == IneligibleReason.USER_LIMIT_REACHED;
    }

    private static StackingModel.Dropped dropReason(Input in, Choice cur, Candidate c, long vendor) {
        Choice ch = switch (c.tier()) {
            case SHOP -> {
                Map<Long, Long> m = new LinkedHashMap<>(cur.shopVouchers());
                m.put(vendor, c.id());
                yield new Choice(m, cur.platformVoucherId(), cur.freeshipVoucherId());
            }
            case PLATFORM -> new Choice(cur.shopVouchers(), c.id(), cur.freeshipVoucherId());
            case FREESHIP -> new Choice(cur.shopVouchers(), cur.platformVoucherId(), c.id());
        };
        Result r = StackingEngine.evaluate(in, ch);
        return r.dropped().stream().filter(d -> d.voucherId() == c.id()).findFirst().orElse(null);
    }

    private static boolean isIn(Choice ch, Candidate c) {
        return switch (c.tier()) {
            case SHOP -> ch.shopVouchers().containsValue(c.id());
            case PLATFORM -> ch.platformVoucherId() != null && ch.platformVoucherId() == c.id();
            case FREESHIP -> ch.freeshipVoucherId() != null && ch.freeshipVoucherId() == c.id();
        };
    }

    private static Choice toChoice(Current cur, Map<Long, Long> shopIdToVendor) {
        Map<Long, Long> m = new LinkedHashMap<>();
        if (cur.shopVouchers() != null) {
            cur.shopVouchers().forEach((shopId, vid) -> {
                Long vendor = shopIdToVendor.get(shopId);
                if (vendor != null && vid != null) {
                    m.put(vendor, vid);
                }
            });
        }
        return new Choice(m, cur.platformVoucherId(), cur.freeshipVoucherId());
    }
}
