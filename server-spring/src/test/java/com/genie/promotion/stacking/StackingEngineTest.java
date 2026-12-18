package com.genie.promotion.stacking;

import static com.genie.promotion.stacking.StackingFixtures.A;
import static com.genie.promotion.stacking.StackingFixtures.B;
import static com.genie.promotion.stacking.StackingFixtures.blocked;
import static com.genie.promotion.stacking.StackingFixtures.candidate;
import static com.genie.promotion.stacking.StackingFixtures.freeship;
import static com.genie.promotion.stacking.StackingFixtures.line;
import static com.genie.promotion.stacking.StackingFixtures.platformFixed;
import static com.genie.promotion.stacking.StackingFixtures.platformPercent;
import static com.genie.promotion.stacking.StackingFixtures.scoped;
import static com.genie.promotion.stacking.StackingFixtures.shop;
import static com.genie.promotion.stacking.StackingFixtures.shopFixed;
import static com.genie.promotion.stacking.StackingFixtures.shopFreeship;
import static com.genie.promotion.stacking.StackingFixtures.shopPercent;
import static org.assertj.core.api.Assertions.assertThat;

import com.genie.common.domain.FundingParty;
import com.genie.promotion.stacking.application.IneligibleReason;
import com.genie.promotion.stacking.application.StackingEngine;
import com.genie.promotion.stacking.application.StackingModel.Candidate;
import com.genie.promotion.stacking.application.StackingModel.Choice;
import com.genie.promotion.stacking.application.StackingModel.Input;
import com.genie.promotion.stacking.application.StackingModel.Line;
import com.genie.promotion.stacking.application.StackingModel.LineShare;
import com.genie.promotion.stacking.application.StackingModel.Result;
import com.genie.promotion.stacking.application.StackingModel.ShopIn;
import com.genie.promotion.stacking.application.StackingModel.ShopShare;
import com.genie.promotion.stacking.application.Tier;
import com.genie.promotion.voucher.domain.DiscountType;
import com.genie.promotion.voucher.domain.VoucherScope;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Bộ tính 3 tầng + Điểm (plan C6 X02.04 — UC-PRO-04, UC-PRO-10). Tiền VND nguyên. */
class StackingEngineTest {

    private static Input input(List<Line> lines, List<ShopIn> shops, List<Candidate> cands, int coins, boolean use) {
        return new Input(lines, shops, cands, coins, use);
    }

    private static Choice shopOnly(long vendor, long voucher) {
        return new Choice(Map.of(vendor, voucher), null, null);
    }

    private static long lineShop(Result r, long cartItemId) {
        return r.lines().stream().filter(l -> l.cartItemId() == cartItemId).mapToLong(LineShare::shop).sum();
    }

    private static long linePlatform(Result r, long cartItemId) {
        return r.lines().stream().filter(l -> l.cartItemId() == cartItemId).mapToLong(LineShare::platform).sum();
    }

    private static ShopShare shopOf(Result r, long vendor) {
        return r.shops().stream().filter(s -> s.vendorUserId() == vendor).findFirst().orElseThrow();
    }

    /** Hai dòng shop A: 300k + 100k, phí ship 15k. */
    private static final List<Line> A2 = List.of(line(1, A, 101, 300_000L), line(2, A, 102, 100_000L));
    private static final List<ShopIn> SA = List.of(shop(A, 15_000));

    @Test
    void noVoucherGivesNoDiscountButCoinCap() {
        Result r = StackingEngine.evaluate(input(A2, SA, List.of(), 1_000_000, false), Choice.NONE);
        assertThat(r.voucherTotal()).isZero();
        assertThat(r.coinApplied()).isZero();
        assertThat(r.coinMax()).isEqualTo(200_000);   // 50% × 400k
    }

    @Test
    void shopFixedIsAllocatedProportionally() {
        Result r = StackingEngine.evaluate(input(A2, SA, List.of(shopFixed(1, A, 50_000, 200_000)), 0, false),
                shopOnly(A, 1));
        assertThat(lineShop(r, 1)).isEqualTo(37_500);
        assertThat(lineShop(r, 2)).isEqualTo(12_500);
        assertThat(shopOf(r, A).shop()).isEqualTo(50_000);
        assertThat(shopOf(r, A).shopVoucher().voucher().id()).isEqualTo(1);
    }

    @Test
    void shopPercentRespectsCap() {
        Result r = StackingEngine.evaluate(input(A2, SA, List.of(shopPercent(1, A, 10, 30_000L, 0)), 0, false),
                shopOnly(A, 1));
        assertThat(shopOf(r, A).shop()).isEqualTo(30_000);
    }

    @Test
    void shopPercentWithoutCapUsesFullPercent() {
        Result r = StackingEngine.evaluate(input(A2, SA, List.of(shopPercent(1, A, 15, null, 0)), 0, false),
                shopOnly(A, 1));
        assertThat(shopOf(r, A).shop()).isEqualTo(60_000);
    }

    @Test
    void minOrderNotMetReportsMissingAmount() {
        Result r = StackingEngine.evaluate(input(A2, SA, List.of(shopFixed(1, A, 50_000, 500_000)), 0, false),
                shopOnly(A, 1));
        assertThat(r.voucherTotal()).isZero();
        assertThat(r.dropped()).singleElement().satisfies(d -> {
            assertThat(d.reason()).isEqualTo(IneligibleReason.MIN_ORDER_NOT_MET);
            assertThat(d.missing()).isEqualTo(100_000);
        });
    }

    @Test
    void voucherOfAnotherShopIsMismatch() {
        Result r = StackingEngine.evaluate(input(A2, SA, List.of(shopFixed(1, B, 10_000, 0)), 0, false),
                shopOnly(A, 1));
        assertThat(r.dropped()).singleElement().extracting(d -> d.reason()).isEqualTo(IneligibleReason.SHOP_MISMATCH);
    }

    @Test
    void platformMinOrderUsesAmountAfterShopTier() {
        List<Candidate> c = List.of(shopFixed(1, A, 50_000, 0), platformFixed(2, 30_000, 300_000));
        Result r = StackingEngine.evaluate(input(A2, SA, c, 0, false), new Choice(Map.of(A, 1L), 2L, null));
        assertThat(r.platform().discount()).isEqualTo(30_000);
        assertThat(linePlatform(r, 1)).isEqualTo(22_500);   // theo phần còn lại 262.500 / 87.500
        assertThat(linePlatform(r, 2)).isEqualTo(7_500);

        List<Candidate> strict = List.of(shopFixed(1, A, 50_000, 0), platformFixed(2, 30_000, 380_000));
        Result r2 = StackingEngine.evaluate(input(A2, SA, strict, 0, false), new Choice(Map.of(A, 1L), 2L, null));
        assertThat(r2.platform()).isNull();
        assertThat(r2.dropped()).singleElement().satisfies(d -> {
            assertThat(d.reason()).isEqualTo(IneligibleReason.MIN_ORDER_NOT_MET);
            assertThat(d.missing()).isEqualTo(30_000);
        });
    }

    @Test
    void shopPlusPlatformCappedAt85PercentPerLine() {
        List<Line> lines = List.of(line(1, A, 101, 100_000L));
        List<Candidate> c = List.of(shopPercent(1, A, 80, null, 0), platformFixed(2, 50_000, 0));
        Result r = StackingEngine.evaluate(input(lines, SA, c, 0, false), new Choice(Map.of(A, 1L), 2L, null));
        assertThat(lineShop(r, 1)).isEqualTo(80_000);
        assertThat(linePlatform(r, 1)).isEqualTo(5_000);
        assertThat(r.capped()).isTrue();
    }

    @Test
    void platformFullyCappedIsReportedAsStackingLimit() {
        List<Line> lines = List.of(line(1, A, 101, 100_000L));
        List<Candidate> c = List.of(shopPercent(1, A, 90, null, 0), platformFixed(2, 10_000, 0));
        Result r = StackingEngine.evaluate(input(lines, SA, c, 0, false), new Choice(Map.of(A, 1L), 2L, null));
        assertThat(r.platform()).isNull();
        assertThat(r.dropped()).singleElement().extracting(d -> d.reason()).isEqualTo(IneligibleReason.STACKING_LIMIT);
    }

    @Test
    void platformPercentAcrossTwoShops() {
        List<Line> lines = List.of(line(1, A, 101, 200_000L), line(2, B, 201, 300_000L));
        List<ShopIn> shops = List.of(shop(A, 15_000), shop(B, 30_000));
        Result r = StackingEngine.evaluate(input(lines, shops, List.of(platformPercent(5, 10, 100_000L, 0)), 0, false),
                new Choice(Map.of(), 5L, null));
        assertThat(r.platform().discount()).isEqualTo(50_000);
        assertThat(shopOf(r, A).platform()).isEqualTo(20_000);
        assertThat(shopOf(r, B).platform()).isEqualTo(30_000);
    }

    @Test
    void freeshipSplitsByShopFees() {
        List<Line> lines = List.of(line(1, A, 101, 200_000L), line(2, B, 201, 300_000L));
        List<ShopIn> shops = List.of(shop(A, 15_000), shop(B, 30_000));
        Result r = StackingEngine.evaluate(input(lines, shops, List.of(freeship(7, 30_000L, 0)), 0, false),
                new Choice(Map.of(), null, 7L));
        assertThat(r.freeship().discount()).isEqualTo(30_000);
        assertThat(shopOf(r, A).freeship()).isEqualTo(10_000);
        assertThat(shopOf(r, B).freeship()).isEqualTo(20_000);
    }

    @Test
    void freeshipWithoutCapCoversWholeFeeButNeverMore() {
        List<Line> lines = List.of(line(1, A, 101, 200_000L), line(2, B, 201, 300_000L));
        List<ShopIn> shops = List.of(shop(A, 15_000), shop(B, 30_000));
        Result r = StackingEngine.evaluate(input(lines, shops, List.of(freeship(7, null, 0)), 0, false),
                new Choice(Map.of(), null, 7L));
        assertThat(r.freeship().discount()).isEqualTo(45_000);
        Result big = StackingEngine.evaluate(input(lines, shops, List.of(freeship(7, 1_000_000L, 0)), 0, false),
                new Choice(Map.of(), null, 7L));
        assertThat(big.freeship().discount()).isEqualTo(45_000);
    }

    @Test
    void freeshipWhenShippingIsAlreadyFree() {
        Result r = StackingEngine.evaluate(input(A2, List.of(shop(A, 0)), List.of(freeship(7, null, 0)), 0, false),
                new Choice(Map.of(), null, 7L));
        assertThat(r.freeship()).isNull();
        assertThat(r.dropped()).singleElement().extracting(d -> d.reason()).isEqualTo(IneligibleReason.NO_SHIPPING_FEE);
    }

    @Test
    void shopFreeshipIsShopFundedAndPlatformFreeshipCoversTheRest() {
        List<Line> lines = List.of(line(1, A, 101, 200_000L), line(2, B, 201, 300_000L));
        List<ShopIn> shops = List.of(shop(A, 15_000), shop(B, 30_000));
        List<Candidate> c = List.of(shopFreeship(1, A, null, 0), freeship(7, null, 0));
        Result r = StackingEngine.evaluate(input(lines, shops, c, 0, false), new Choice(Map.of(A, 1L), null, 7L));
        assertThat(shopOf(r, A).shop()).isEqualTo(15_000);        // shop A tự chịu phí ship
        assertThat(shopOf(r, A).freeship()).isZero();
        assertThat(shopOf(r, B).freeship()).isEqualTo(30_000);
    }

    @Test
    void shopFreeshipNeverExceedsMerchandise() {
        List<Line> lines = List.of(line(1, A, 101, 10_000L));
        Result r = StackingEngine.evaluate(input(lines, List.of(shop(A, 30_000)), List.of(shopFreeship(1, A, null, 0)),
                0, false), shopOnly(A, 1));
        assertThat(shopOf(r, A).shop()).isEqualTo(10_000);
    }

    @Test
    void coinsCappedAtHalfOfMerchandiseAfterVouchers() {
        List<Line> lines = List.of(line(1, A, 101, 1_000L));
        Result r = StackingEngine.evaluate(input(lines, SA, List.of(), 900, true), Choice.NONE);
        assertThat(r.coinMax()).isEqualTo(500);
        assertThat(r.coinApplied()).isEqualTo(500);
        Result off = StackingEngine.evaluate(input(lines, SA, List.of(), 900, false), Choice.NONE);
        assertThat(off.coinApplied()).isZero();
        assertThat(off.coinMax()).isEqualTo(500);
    }

    @Test
    void coinsBaseExcludesVoucherDiscounts() {
        List<Line> lines = List.of(line(1, A, 101, 1_000_000L));
        List<Candidate> c = List.of(shopFixed(1, A, 100_000, 0), platformFixed(2, 50_000, 0));
        Result r = StackingEngine.evaluate(input(lines, SA, c, 2_000_000, true), new Choice(Map.of(A, 1L), 2L, null));
        assertThat(r.coinApplied()).isEqualTo(425_000);
        Result small = StackingEngine.evaluate(input(lines, SA, c, 1_250, true), new Choice(Map.of(A, 1L), 2L, null));
        assertThat(small.coinApplied()).isEqualTo(1_250);
    }

    @Test
    void coinsAreAllocatedAcrossShopsAndSumExactly() {
        List<Line> lines = List.of(line(1, A, 101, 333_333L), line(2, B, 201, 666_667L), line(3, B, 202, 1L));
        List<ShopIn> shops = List.of(shop(A, 0), shop(B, 0));
        Result r = StackingEngine.evaluate(input(lines, shops, List.of(), 100_001, true), Choice.NONE);
        long sum = r.lines().stream().mapToLong(LineShare::coin).sum();
        assertThat(sum).isEqualTo(r.coinApplied()).isEqualTo(100_001);
        assertThat(shopOf(r, A).coin() + shopOf(r, B).coin()).isEqualTo(100_001);
    }

    @Test
    void lineTotalsNeverGoNegative() {
        List<Line> lines = List.of(line(1, A, 101, 10_000L));
        List<Candidate> c = List.of(shopFixed(1, A, 50_000, 0), platformFixed(2, 50_000, 0));
        Result r = StackingEngine.evaluate(input(lines, SA, c, 1_000_000, true), new Choice(Map.of(A, 1L), 2L, null));
        LineShare l = r.lines().get(0);
        assertThat(l.shop() + l.platform() + l.coin()).isLessThanOrEqualTo(10_000);
        assertThat(l.shop()).isEqualTo(10_000);
    }

    @Test
    void categoryScopeIncludesChildCategories() {
        List<Line> lines = List.of(line(1, A, 101, 200_000L, 5L, 1L), line(2, A, 102, 100_000L, 9L));
        Candidate c = scoped(shopFixed(1, A, 30_000, 150_000), VoucherScope.CATEGORY, Set.of(1L), Set.of(), Set.of(),
                Set.of());
        Result r = StackingEngine.evaluate(input(lines, SA, List.of(c), 0, false), shopOnly(A, 1));
        assertThat(lineShop(r, 1)).isEqualTo(30_000);
        assertThat(lineShop(r, 2)).isZero();
    }

    @Test
    void excludedProductAndCategoryAreSkipped() {
        List<Line> lines = List.of(line(1, A, 7, 200_000L, 3L), line(2, A, 8, 100_000L, 4L));
        Candidate c = scoped(shopFixed(1, A, 30_000, 0), VoucherScope.ALL, Set.of(), Set.of(), Set.of(4L), Set.of(7L));
        Result r = StackingEngine.evaluate(input(lines, SA, List.of(c), 0, false), shopOnly(A, 1));
        assertThat(r.dropped()).singleElement().extracting(d -> d.reason()).isEqualTo(IneligibleReason.NO_MATCHING_ITEMS);
    }

    @Test
    void productScopeCountsOnlyListedProducts() {
        List<Line> lines = List.of(line(1, A, 7, 200_000L), line(2, A, 8, 100_000L));
        Candidate c = scoped(shopPercent(1, A, 10, null, 0), VoucherScope.PRODUCT, Set.of(), Set.of(8L), Set.of(),
                Set.of());
        Result r = StackingEngine.evaluate(input(lines, SA, List.of(c), 0, false), shopOnly(A, 1));
        assertThat(lineShop(r, 2)).isEqualTo(10_000);
        assertThat(lineShop(r, 1)).isZero();
    }

    @Test
    void blockedVoucherIsDroppedWithItsReason() {
        Candidate c = blocked(platformFixed(2, 10_000, 0), IneligibleReason.OUT_OF_QUOTA);
        Result r = StackingEngine.evaluate(input(A2, SA, List.of(c), 0, false), new Choice(Map.of(), 2L, null));
        assertThat(r.dropped()).singleElement().extracting(d -> d.reason()).isEqualTo(IneligibleReason.OUT_OF_QUOTA);
    }

    @Test
    void unknownVoucherIsDropped() {
        Result r = StackingEngine.evaluate(input(A2, SA, List.of(), 0, false), new Choice(Map.of(), 99L, null));
        assertThat(r.dropped()).singleElement().extracting(d -> d.voucherId()).isEqualTo(99L);
    }

    @Test
    void bestPicksLargestShopVoucherPerShop() {
        List<Candidate> c = List.of(shopFixed(1, A, 50_000, 0), shopPercent(2, A, 10, 30_000L, 0),
                shopFixed(3, A, 90_000, 500_000));
        Choice best = StackingEngine.best(input(A2, SA, c, 0, false));
        assertThat(best.shopVouchers()).containsEntry(A, 1L);
    }

    @Test
    void bestTriesPlatformAndFreeshipCombinations() {
        List<Line> lines = List.of(line(1, A, 101, 200_000L), line(2, B, 201, 300_000L));
        List<ShopIn> shops = List.of(shop(A, 15_000), shop(B, 30_000));
        List<Candidate> c = List.of(platformFixed(5, 20_000, 0), platformPercent(6, 10, 40_000L, 0),
                platformFixed(8, 100_000, 1_000_000), freeship(7, 30_000L, 0), freeship(9, null, 0));
        Choice best = StackingEngine.best(input(lines, shops, c, 0, false));
        assertThat(best.platformVoucherId()).isEqualTo(6L);   // 10% = 50k → trần 40k > 20k; 100k chưa đủ tối thiểu
        assertThat(best.freeshipVoucherId()).isEqualTo(9L);   // toàn bộ 45k > 30k
    }

    @Test
    void bestPrefersFewerPlatformFundedOnTie() {
        Candidate platform = platformFixed(5, 20_000, 0);
        Candidate co = candidate(6, Tier.PLATFORM, null, DiscountType.FIXED_AMOUNT, 20_000, null, 0,
                FundingParty.CO_SPONSOR);
        Choice best = StackingEngine.best(input(A2, SA, List.of(platform, co), 0, false));
        assertThat(best.platformVoucherId()).isEqualTo(6L);
    }

    @Test
    void estimateForPickerUsesCurrentSelection() {
        List<Candidate> c = List.of(shopFixed(1, A, 50_000, 0), platformFixed(2, 30_000, 300_000),
                platformFixed(3, 30_000, 380_000));
        Input in = input(A2, SA, c, 0, false);
        Choice current = new Choice(Map.of(A, 1L), null, null);
        assertThat(StackingEngine.estimate(in, current, c.get(1), 0)).contains(30_000L);
        assertThat(StackingEngine.estimate(in, current, c.get(2), 0)).isEmpty();   // 350k < 380k sau voucher shop
    }

    @Test
    void bestComboForTenShopsIsFast() {
        List<Line> lines = new ArrayList<>();
        List<ShopIn> shops = new ArrayList<>();
        List<Candidate> c = new ArrayList<>();
        long id = 1;
        for (long v = 1; v <= 10; v++) {
            shops.add(shop(v, 20_000));
            for (int k = 0; k < 3; k++) {
                lines.add(line(v * 10 + k, v, v * 100 + k, 150_000L + k * 1_000));
            }
            for (int k = 0; k < 5; k++) {
                c.add(shopFixed(id++, v, 10_000L + k * 5_000, k * 100_000L));
            }
        }
        for (int k = 0; k < 5; k++) {
            c.add(platformPercent(id++, 5 + k, 50_000L, k * 500_000L));
            c.add(freeship(id++, 15_000L * (k + 1), 0));
        }
        Input in = input(lines, shops, c, 500_000, true);
        StackingEngine.best(in);   // làm nóng JIT
        long start = System.nanoTime();
        Choice best = StackingEngine.best(in);
        Result r = StackingEngine.evaluate(in, best);
        long ms = (System.nanoTime() - start) / 1_000_000;
        assertThat(r.dropped()).isEmpty();
        assertThat(best.shopVouchers()).hasSize(10);
        assertThat(ms).as("giỏ 10 shop × 5 ứng viên (mục tiêu < 50 ms; ngưỡng test 250 ms cho máy CI chậm)")
                .isLessThan(250);
    }
}
