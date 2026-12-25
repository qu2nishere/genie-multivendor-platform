package com.genie.promotion.stacking;

import com.genie.common.domain.FundingParty;
import com.genie.promotion.stacking.application.IneligibleReason;
import com.genie.promotion.stacking.application.StackingModel.Candidate;
import com.genie.promotion.stacking.application.StackingModel.Line;
import com.genie.promotion.stacking.application.StackingModel.ShopIn;
import com.genie.promotion.stacking.application.Tier;
import com.genie.promotion.voucher.domain.DiscountType;
import com.genie.promotion.voucher.domain.VoucherScope;
import java.util.Set;

/** Dựng nhanh dữ liệu cho test bộ tính. Shop A = vendor 10, shop B = vendor 20. */
final class StackingFixtures {

    static final long A = 10;
    static final long B = 20;

    private StackingFixtures() {
    }

    static Line line(long cartItemId, long vendor, long productId, long amount, Long... categories) {
        return new Line(cartItemId, vendor, productId, Set.of(categories), amount);
    }

    static ShopIn shop(long vendor, long fee) {
        return new ShopIn(vendor, vendor * 100, fee, false);
    }

    /** Shop đã tự miễn trọn phí ship (Freeship Threshold / Seller-paid). */
    static ShopIn freeShop(long vendor) {
        return new ShopIn(vendor, vendor * 100, 0, true);
    }

    static Candidate shopFixed(long id, long vendor, long value, long minOrder) {
        return candidate(id, Tier.SHOP, vendor, DiscountType.FIXED_AMOUNT, value, null, minOrder, FundingParty.VENDOR);
    }

    static Candidate shopPercent(long id, long vendor, long pct, Long cap, long minOrder) {
        return candidate(id, Tier.SHOP, vendor, DiscountType.PERCENTAGE, pct, cap, minOrder, FundingParty.VENDOR);
    }

    static Candidate platformFixed(long id, long value, long minOrder) {
        return candidate(id, Tier.PLATFORM, null, DiscountType.FIXED_AMOUNT, value, null, minOrder, FundingParty.PLATFORM);
    }

    static Candidate platformPercent(long id, long pct, Long cap, long minOrder) {
        return candidate(id, Tier.PLATFORM, null, DiscountType.PERCENTAGE, pct, cap, minOrder, FundingParty.PLATFORM);
    }

    static Candidate freeship(long id, Long cap, long minOrder) {
        return candidate(id, Tier.FREESHIP, null, DiscountType.FREESHIP, 0, cap, minOrder, FundingParty.PLATFORM);
    }

    static Candidate candidate(long id, Tier tier, Long vendor, DiscountType type, long value, Long cap, long minOrder,
                               FundingParty funded) {
        return new Candidate(id, "V" + id, tier, vendor, type, value, cap, minOrder, funded, VoucherScope.ALL, Set.of(),
                Set.of(), Set.of(), Set.of(), null, true, 1);
    }

    static Candidate scoped(Candidate c, VoucherScope scope, Set<Long> categories, Set<Long> products,
                            Set<Long> excludedCategories, Set<Long> excludedProducts) {
        return new Candidate(c.id(), c.code(), c.tier(), c.vendorUserId(), c.discountType(), c.value(), c.maxCap(),
                c.minOrder(), c.fundedBy(), scope, categories, products, excludedCategories, excludedProducts,
                c.blocked(), c.saved(), c.priority());
    }

    /** Giới hạn shop của voucher freeship sàn ({@code only} rỗng = mọi shop). */
    static Candidate vendors(Candidate c, Set<Long> only, Set<Long> excluded) {
        return new Candidate(c.id(), c.code(), c.tier(), c.vendorUserId(), c.discountType(), c.value(), c.maxCap(),
                c.minOrder(), c.fundedBy(), c.scope(), c.categoryIds(), c.productIds(), c.excludedCategoryIds(),
                c.excludedProductIds(), c.blocked(), c.saved(), c.priority(), only, excluded);
    }

    static Candidate blocked(Candidate c, IneligibleReason reason) {
        return new Candidate(c.id(), c.code(), c.tier(), c.vendorUserId(), c.discountType(), c.value(), c.maxCap(),
                c.minOrder(), c.fundedBy(), c.scope(), c.categoryIds(), c.productIds(), c.excludedCategoryIds(),
                c.excludedProductIds(), reason, c.saved(), c.priority());
    }
}
