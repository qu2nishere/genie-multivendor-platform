package com.genie.promotion.stacking;

import static com.genie.promotion.stacking.StackingFixtures.A;
import static com.genie.promotion.stacking.StackingFixtures.B;
import static com.genie.promotion.stacking.StackingFixtures.blocked;
import static com.genie.promotion.stacking.StackingFixtures.freeShop;
import static com.genie.promotion.stacking.StackingFixtures.freeship;
import static com.genie.promotion.stacking.StackingFixtures.vendors;
import static com.genie.promotion.stacking.StackingFixtures.line;
import static com.genie.promotion.stacking.StackingFixtures.platformFixed;
import static com.genie.promotion.stacking.StackingFixtures.platformPercent;
import static com.genie.promotion.stacking.StackingFixtures.scoped;
import static com.genie.promotion.stacking.StackingFixtures.shop;
import static com.genie.promotion.stacking.StackingFixtures.shopFixed;
import static com.genie.promotion.stacking.StackingFixtures.shopPercent;
import static org.assertj.core.api.Assertions.assertThat;

import com.genie.promotion.stacking.application.IneligibleReason;
import com.genie.promotion.stacking.application.StackingEngine;
import com.genie.promotion.stacking.application.VoucherEligibility;
import com.genie.promotion.stacking.application.StackingModel.Candidate;
import com.genie.promotion.stacking.application.StackingModel.Choice;
import com.genie.promotion.stacking.application.StackingModel.Input;
import com.genie.promotion.stacking.application.StackingModel.Line;
import com.genie.promotion.stacking.application.StackingModel.LineShare;
import com.genie.promotion.stacking.application.StackingModel.Result;
import com.genie.promotion.stacking.application.StackingModel.ShopIn;
import com.genie.promotion.stacking.application.StackingModel.ShopShare;
import com.genie.promotion.voucher.domain.VoucherScope;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Bộ tính 3 tầng + Điểm (plan C6 X02.04 — UC-PRO-04, UC-PRO-10). Tiền VND nguyên. */
class StackingEngineTest {

    private static Input input(List<Line> lines, List<ShopIn> shops, List<Candidate> cands, int coins, boolean use) {
        return new Input(lines, shops, cands, coins, use, 1_000);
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
    void coinsCappedAtHalfOfMerchandiseAfterVouchers() {
        List<Line> lines = List.of(line(1, A, 101, 10_000L));
        Result r = StackingEngine.evaluate(input(lines, SA, List.of(), 9_000, true), Choice.NONE);
        assertThat(r.coinMax()).isEqualTo(5_000);
        assertThat(r.coinApplied()).isEqualTo(5_000);
        Result off = StackingEngine.evaluate(input(lines, SA, List.of(), 9_000, false), Choice.NONE);
        assertThat(off.coinApplied()).isZero();
        assertThat(off.coinMax()).isEqualTo(5_000);
    }

    // ===== Price Floor (policy 4.5) =====

    @Test
    void priceFloorLimitsCoinsFirst() {
        Result cheap = StackingEngine.evaluate(input(List.of(line(1, A, 101, 1_000L)), SA, List.of(), 900, true),
                Choice.NONE);
        assertThat(cheap.coinMax()).isZero();
        Result some = StackingEngine.evaluate(input(List.of(line(1, A, 101, 1_800L)), SA, List.of(), 900, true),
                Choice.NONE);
        assertThat(some.coinApplied()).isEqualTo(800);
        Result below = StackingEngine.evaluate(input(List.of(line(1, A, 101, 600L)), SA, List.of(), 900, true),
                Choice.NONE);
        assertThat(below.coinMax()).isZero();   // hàng rẻ hơn 1.000₫ → giữ nguyên tiền hàng
    }

    @Test
    void priceFloorCutsPlatformBeforeShop() {
        // 4.000₫: shop 2.000 + sàn muốn 2.000 (trần 85% = 3.400 → còn 1.400) → còn 600 < 1.000 → sàn chỉ còn 1.000
        List<Line> lines = List.of(line(1, A, 101, 4_000L));
        List<Candidate> c = List.of(shopFixed(1, A, 2_000, 0), platformFixed(2, 2_000, 0));
        Result r = StackingEngine.evaluate(input(lines, SA, c, 5_000, true), new Choice(Map.of(A, 1L), 2L, null));
        assertThat(lineShop(r, 1)).isEqualTo(2_000);
        assertThat(linePlatform(r, 1)).isEqualTo(1_000);
        assertThat(r.coinApplied()).isZero();
        assertThat(r.capped()).isTrue();
    }

    @Test
    void priceFloorCutsShopVoucherAcrossShopsWhenNothingElseIsLeft() {
        List<Line> lines = List.of(line(1, A, 101, 2_000L), line(2, B, 201, 1_000L));
        List<ShopIn> shops = List.of(shop(A, 15_000), shop(B, 15_000));
        List<Candidate> c = List.of(shopFixed(1, A, 1_700, 0), shopFixed(2, B, 850, 0));
        Result r = StackingEngine.evaluate(input(lines, shops, c, 0, false),
                new Choice(Map.of(A, 1L, B, 2L), null, null));
        assertThat(shopOf(r, A).shop()).isEqualTo(1_150);   // mã giảm nhiều nhất bị cắt trước
        assertThat(shopOf(r, B).shop()).isEqualTo(850);     // tổng 2.000 = 3.000 − 1.000
        assertThat(shopOf(r, A).shopVoucher().discount()).isEqualTo(shopOf(r, A).shop());
    }

    @Test
    void shopVoucherAloneIsCappedAt85Percent() {
        List<Line> lines = List.of(line(1, A, 101, 20_000L));
        Result r = StackingEngine.evaluate(input(lines, SA, List.of(shopFixed(1, A, 18_000, 0)), 0, false),
                shopOnly(A, 1));
        assertThat(lineShop(r, 1)).isEqualTo(17_000);
        assertThat(r.capped()).isTrue();
    }

    // ===== Freeship Voucher gặp shop tự miễn ship (policy 5.3 bước 3) =====

    @Test
    void selfFreeShopIsExcludedFromFreeshipMinimumAndShare() {
        List<Line> lines = List.of(line(1, A, 101, 400_000L), line(2, B, 201, 150_000L));
        List<ShopIn> shops = List.of(freeShop(A), shop(B, 30_000));
        Result min = StackingEngine.evaluate(input(lines, shops, List.of(freeship(7, 30_000L, 200_000)), 0, false),
                new Choice(Map.of(), null, 7L));
        assertThat(min.dropped()).singleElement().satisfies(d -> {
            assertThat(d.reason()).isEqualTo(IneligibleReason.MIN_ORDER_NOT_MET);
            assertThat(d.missing()).isEqualTo(50_000);   // chỉ tính 150k của shop B
        });
        Result ok = StackingEngine.evaluate(input(lines, shops, List.of(freeship(7, 30_000L, 150_000)), 0, false),
                new Choice(Map.of(), null, 7L));
        assertThat(shopOf(ok, B).freeship()).isEqualTo(30_000);
        assertThat(shopOf(ok, A).freeship()).isZero();
    }

    @Test
    void freeshipIsDroppedWithoutLosingAUseWhenEveryShopIsSelfFree() {
        Result r = StackingEngine.evaluate(input(A2, List.of(freeShop(A)), List.of(freeship(7, 30_000L, 0)), 0, false),
                new Choice(Map.of(), null, 7L));
        assertThat(r.freeship()).isNull();
        assertThat(r.dropped()).singleElement().extracting(d -> d.reason())
                .isEqualTo(IneligibleReason.SHOP_ALREADY_FREESHIP);
    }

    // ===== Bài mẫu trong policy phần C =====

    private static final long DIEN_TU = 1, DIEN_THOAI = 2, VI_TINH = 3, ME_BE = 4, THOI_TRANG = 5, NAM = 6, NU = 7;

    /** Policy 5.3 bước 2: chỉ một số shop / trừ một số shop / vừa chọn vừa loại. */
    @Test
    void freeshipVendorScope() {
        List<Line> lines = List.of(line(1, A, 101, 100_000L), line(2, B, 201, 300_000L));
        List<ShopIn> shops = List.of(shop(A, 15_000), shop(B, 30_000));
        Candidate any = freeship(7, 50_000L, 0);
        Choice use = new Choice(Map.of(), null, 7L);

        Result only = StackingEngine.evaluate(input(lines, shops, List.of(vendors(any, Set.of(A), Set.of())), 0, false), use);
        assertThat(shopOf(only, A).freeship()).isEqualTo(15_000);
        assertThat(shopOf(only, B).freeship()).isZero();
        Result except = StackingEngine.evaluate(input(lines, shops, List.of(vendors(any, Set.of(), Set.of(A))), 0, false), use);
        assertThat(shopOf(except, A).freeship()).isZero();
        assertThat(shopOf(except, B).freeship()).isEqualTo(30_000);
        Result both = StackingEngine.evaluate(input(lines, shops, List.of(vendors(any, Set.of(A, B), Set.of(A))), 0, false),
                use);
        assertThat(shopOf(both, A).freeship()).isZero();
        assertThat(shopOf(both, B).freeship()).isEqualTo(30_000);

        // đơn tối thiểu chỉ tính hàng của shop trong phạm vi: shop A có 100k dù cả giỏ 400k
        Result min = StackingEngine.evaluate(input(lines, shops, List.of(vendors(freeship(7, 50_000L, 200_000), Set.of(A),
                Set.of())), 0, false), use);
        assertThat(min.dropped().get(0).reason()).isEqualTo(IneligibleReason.MIN_ORDER_NOT_MET);
        assertThat(min.dropped().get(0).missing()).isEqualTo(100_000);
        // không shop nào trong giỏ thuộc phạm vi
        Result none = StackingEngine.evaluate(input(lines, shops, List.of(vendors(any, Set.of(99L), Set.of())), 0, false), use);
        assertThat(none.dropped().get(0).reason()).isEqualTo(IneligibleReason.SHOP_NOT_IN_SCOPE);
        // shop trong phạm vi đã tự miễn ship → lý do đúng, không phải "ngoài phạm vi"
        Result free = StackingEngine.evaluate(input(lines, List.of(freeShop(A), shop(B, 30_000)),
                List.of(vendors(any, Set.of(A), Set.of())), 0, false), use);
        assertThat(free.dropped().get(0).reason()).isEqualTo(IneligibleReason.SHOP_ALREADY_FREESHIP);
    }

    /** D3: shop miễn ship từ 300k; điện thoại 200k + bóp 50k; dùng thêm voucher shop 10k thì rớt freeship. */
    @Test
    void policyD3BestComboKeepsTheFreeshipVoucher() {
        List<Line> lines = List.of(line(1, A, 101, 200_000L, DIEN_THOAI, DIEN_TU), line(2, A, 102, 50_000L, THOI_TRANG));
        Candidate shopV = scoped(shopFixed(1, A, 10_000, 0), VoucherScope.PRODUCT, Set.of(), Set.of(101L), Set.of(), Set.of());
        Candidate ship = scoped(freeship(7, 30_000L, 200_000), VoucherScope.CATEGORY, Set.of(DIEN_TU), Set.of(), Set.of(),
                Set.of());
        Input in = input(lines, List.of(shop(A, 30_000)), List.of(shopV, ship), 0, false);
        Result withShop = StackingEngine.evaluate(in, new Choice(Map.of(A, 1L), null, 7L));
        assertThat(withShop.voucherTotal()).isEqualTo(10_000);   // khách trả 270k
        Choice best = StackingEngine.best(in);
        assertThat(best.shopVouchers()).isEmpty();
        assertThat(best.freeshipVoucherId()).isEqualTo(7L);
        assertThat(StackingEngine.evaluate(in, best).voucherTotal()).isEqualTo(30_000);   // khách trả 250k
    }

    /** D4: 80% chưa chạm trần; 6.000₫ dùng 3.000 Điểm. */
    @Test
    void policyD4SmallOrders() {
        Result a = StackingEngine.evaluate(input(List.of(line(1, A, 101, 20_000L)), SA,
                List.of(shopFixed(1, A, 16_000, 0), freeship(7, 15_000L, 0)), 0, false), new Choice(Map.of(A, 1L), null, 7L));
        assertThat(20_000 + 15_000 - a.voucherTotal()).isEqualTo(4_000);
        assertThat(a.capped()).isFalse();
        Result b = StackingEngine.evaluate(input(List.of(line(1, A, 101, 6_000L)), SA, List.of(freeship(7, 15_000L, 0)),
                3_000, true), new Choice(Map.of(), null, 7L));
        assertThat(b.coinApplied()).isEqualTo(3_000);
    }

    @Test
    void policyK1HitsThe85PercentCap() {
        List<Candidate> c = List.of(shopFixed(1, A, 50_000, 0), platformFixed(2, 50_000, 0));
        Result r = StackingEngine.evaluate(input(List.of(line(1, A, 101, 100_000L)), SA, c, 20_000, true),
                new Choice(Map.of(A, 1L), 2L, null));
        assertThat(lineShop(r, 1)).isEqualTo(50_000);
        assertThat(linePlatform(r, 1)).isEqualTo(35_000);
        assertThat(r.coinApplied()).isEqualTo(7_500);
    }

    @Test
    void policyK2OddAmount() {
        Result r = StackingEngine.evaluate(input(List.of(line(1, A, 101, 99_999L)), SA,
                List.of(shopFixed(1, A, 10_000, 0)), 5_000, true), shopOnly(A, 1));
        assertThat(99_999 - r.voucherTotal() - r.coinApplied() + 30_000).isEqualTo(114_999);
    }

    /** K3: ba shop, chia đúng từng dòng, bộ tự chọn trùng lời giải. */
    @Test
    void policyK3ThreeShops() {
        long c3 = 3;
        List<Line> lines = List.of(line(1, A, 101, 300_000L, DIEN_THOAI, DIEN_TU), line(2, A, 102, 200_000L, VI_TINH, DIEN_TU),
                line(3, A, 103, 1_000_000L, ME_BE), line(4, B, 201, 250_000L, NAM, THOI_TRANG),
                line(5, B, 202, 150_000L, NU, THOI_TRANG), line(6, c3, 301, 500_000L, DIEN_THOAI, DIEN_TU));
        List<ShopIn> shops = List.of(shop(A, 30_000), freeShop(B), shop(c3, 15_000));
        List<Candidate> c = List.of(
                scoped(shopFixed(1, A, 20_000, 0), VoucherScope.CATEGORY, Set.of(ME_BE), Set.of(), Set.of(), Set.of()),
                scoped(shopFixed(2, B, 20_000, 0), VoucherScope.CATEGORY, Set.of(THOI_TRANG), Set.of(), Set.of(NU), Set.of()),
                scoped(shopPercent(3, B, 10, 30_000L, 0), VoucherScope.CATEGORY, Set.of(NAM), Set.of(), Set.of(), Set.of()),
                scoped(platformPercent(4, 10, 100_000L, 800_000), VoucherScope.CATEGORY, Set.of(DIEN_TU), Set.of(),
                        Set.of(VI_TINH), Set.of()),
                scoped(platformFixed(5, 50_000, 1_000_000), VoucherScope.CATEGORY, Set.of(ME_BE), Set.of(), Set.of(), Set.of()),
                freeship(6, 40_000L, 500_000));
        Input in = input(lines, shops, c, 60_000, true);
        Choice best = StackingEngine.best(in);
        assertThat(best).isEqualTo(new Choice(Map.of(A, 1L, B, 3L), 4L, 6L));
        Result r = StackingEngine.evaluate(in, best);
        assertThat(r.lines()).containsExactly(new LineShare(1, 0, 30_000, 7_120), new LineShare(2, 0, 0, 5_274),
                new LineShare(3, 20_000, 0, 25_848), new LineShare(4, 25_000, 0, 5_934), new LineShare(5, 0, 0, 3_956),
                new LineShare(6, 0, 50_000, 11_868));
        assertThat(r.shops()).extracting(ShopShare::freeship).containsExactly(26_667L, 0L, 13_333L);
        assertThat(2_400_000 + 45_000 - r.voucherTotal() - r.coinApplied()).isEqualTo(2_220_000);
        Result p2 = StackingEngine.evaluate(in, new Choice(Map.of(A, 1L), 5L, null));
        assertThat(p2.dropped()).singleElement().extracting(d -> d.missing()).isEqualTo(20_000L);
    }

    /** Giỏ ngẫu nhiên: chia khớp tổng, không âm, không quá 85%, giữ Price Floor; bộ tự chọn không thua bộ vét cạn. */
    @Test
    void randomCartsKeepTheMoneyInvariants() {
        java.util.Random rnd = new java.util.Random(20261222);
        for (int n = 0; n < 1_500; n++) {
            int shopCount = 1 + rnd.nextInt(3);
            List<Line> lines = new ArrayList<>();
            List<ShopIn> shops = new ArrayList<>();
            List<Candidate> c = new ArrayList<>();
            long id = 1;
            int scale = rnd.nextBoolean() ? 5_000 : 400_000;
            for (long v = 1; v <= shopCount; v++) {
                shops.add(rnd.nextInt(3) == 0 ? freeShop(v) : shop(v, 15_000L * (1 + rnd.nextInt(2))));
                for (int k = 0; k <= rnd.nextInt(3); k++) {
                    lines.add(line(v * 10 + k, v, v * 100 + k, 1 + rnd.nextInt(scale), 1L + rnd.nextInt(3)));
                }
                for (int k = 0; k < 2; k++) {
                    c.add(shopFixed(id++, v, 1 + rnd.nextInt(scale), rnd.nextInt(scale)));
                }
            }
            c.add(platformPercent(id++, 1 + rnd.nextInt(100), rnd.nextBoolean() ? null : 50_000L, rnd.nextInt(scale)));
            c.add(scoped(platformFixed(id++, 1 + rnd.nextInt(scale), rnd.nextInt(scale)), VoucherScope.CATEGORY, Set.of(1L),
                    Set.of(), Set.of(), Set.of()));
            c.add(freeship(id++, 1_000L + rnd.nextInt(40_000), rnd.nextInt(scale)));
            Input in = input(lines, shops, c, rnd.nextInt(scale), true);
            Result r = StackingEngine.evaluate(in, StackingEngine.best(in));

            long subtotal = 0, left = 0, shopSum = 0, platformSum = 0, coinSum = 0;
            for (int k = 0; k < lines.size(); k++) {
                LineShare s = r.lines().get(k);
                long amount = lines.get(k).amount();
                assertThat(s.shop()).isNotNegative();
                assertThat(s.platform()).isNotNegative();
                assertThat(s.coin()).isNotNegative();
                assertThat(s.shop() + s.platform()).isLessThanOrEqualTo(amount * 85 / 100);
                assertThat(s.shop() + s.platform() + s.coin()).isLessThanOrEqualTo(amount);
                subtotal += amount;
                left += amount - s.shop() - s.platform() - s.coin();
                shopSum += s.shop();
                platformSum += s.platform();
                coinSum += s.coin();
            }
            assertThat(left).isGreaterThanOrEqualTo(Math.min(1_000, subtotal));
            assertThat(r.shops().stream().mapToLong(ShopShare::shop).sum()).isEqualTo(shopSum);
            assertThat(r.shops().stream().filter(s -> s.shopVoucher() != null)
                    .mapToLong(s -> s.shopVoucher().discount()).sum()).isEqualTo(shopSum);
            assertThat(r.platform() == null ? 0 : r.platform().discount()).isEqualTo(platformSum);
            assertThat(r.coinApplied()).isEqualTo(coinSum);
            assertThat(r.shops().stream().mapToLong(ShopShare::freeship).sum())
                    .isEqualTo(r.freeship() == null ? 0 : r.freeship().discount());
            assertThat(r.dropped()).isEmpty();
        }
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
        assertThat(l.shop()).isEqualTo(8_500);   // voucher shop một mình cũng không quá 85% (policy 4.5)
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

    /** Bảng policy 4.2 — cây Điện tử (1) > Điện thoại (11) > Android (111), Điện tử > Laptop (12). */
    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
            // chọn, loại trừ, đường dẫn ngành của món, có áp dụng
            "1,  -,  1,         true",
            "1,  -,  1 11,      true",
            "1,  -,  1 11 111,  true",
            "11, -,  1,         false",
            "11, -,  1 12,      false",
            "11, -,  1 11 111,  true",
            "1,  11, 1 11,      false",
            "1,  11, 1 11 111,  false",
            "1,  11, 1 12,      true",
            "1,  11, 1,         true"})
    void categoryNeverClimbsToTheParent(long chosen, Long excluded, String path, boolean applies) {
        Long[] cats = java.util.Arrays.stream(path.split(" ")).map(Long::valueOf).toArray(Long[]::new);
        Candidate c = scoped(shopFixed(1, A, 30_000, 0), VoucherScope.CATEGORY, Set.of(chosen), Set.of(),
                excluded == null ? Set.of() : Set.of(excluded), Set.of());
        assertThat(VoucherEligibility.inScope(c, line(1, A, 101, 200_000L, cats))).isEqualTo(applies);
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
