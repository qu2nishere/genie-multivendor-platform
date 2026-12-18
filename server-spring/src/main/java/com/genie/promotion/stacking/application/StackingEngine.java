package com.genie.promotion.stacking.application;

import com.genie.common.domain.FundingParty;
import com.genie.promotion.stacking.application.StackingModel.Applied;
import com.genie.promotion.stacking.application.StackingModel.Candidate;
import com.genie.promotion.stacking.application.StackingModel.Choice;
import com.genie.promotion.stacking.application.StackingModel.Dropped;
import com.genie.promotion.stacking.application.StackingModel.Input;
import com.genie.promotion.stacking.application.StackingModel.Line;
import com.genie.promotion.stacking.application.StackingModel.LineShare;
import com.genie.promotion.stacking.application.StackingModel.Result;
import com.genie.promotion.stacking.application.StackingModel.ShopIn;
import com.genie.promotion.stacking.application.StackingModel.ShopShare;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Bộ tính xếp chồng voucher 3 tầng + Điểm (UC-PRO-04, UC-PRO-10; plan C6 N2, N4, N5, D3, D5, D6, D9) — hàm thuần, dùng
 * chung cho xem trước (6.8), Voucher Picker (6.9) và đặt hàng (6.10).
 * <ol>
 *   <li>Tầng 1 — Shop: ≤ 1 mã / shop, trên tiền hàng hợp lệ của shop; mã shop FREESHIP trừ phí ship của shop đó nhưng
 *       ghi vào phần giảm của shop (shop chịu) và không vượt tiền hàng hợp lệ.</li>
 *   <li>Tầng 2 — Sàn: ≤ 1 mã, đơn tối thiểu tính trên tiền hàng sau tầng 1; phân bổ theo dòng; trần
 *       <b>Shop + Sàn ≤ 85%</b> thành tiền mỗi dòng (phần vượt bị cắt — {@code capped}).</li>
 *   <li>Tầng 3 — Freeship sàn: ≤ 1 mã, trừ vào phí ship còn lại, chia theo phí của từng shop, không vượt phí thật.</li>
 *   <li>Điểm: {@code N = min(số dư, ⌊50% × (tiền hàng − voucher Shop − voucher Sàn)⌋)}, 1 Điểm = 1₫, phân bổ theo dòng.</li>
 * </ol>
 */
public final class StackingEngine {

    /** Trần tổng giảm tầng 1 + 2 trên thành tiền mỗi dòng (%). */
    static final int CAP_PERCENT = 85;
    /** Điểm dùng tối đa trên tiền hàng sau voucher (%). */
    static final int COIN_PERCENT = 50;
    /** Số ứng viên tối đa mỗi tầng khi tìm bộ tốt nhất (D6). */
    static final int MAX_CANDIDATES = 5;

    private StackingEngine() {
    }

    // ===================== tính một bộ mã =====================

    /** Tính đủ 3 tầng + Điểm cho {@code choice}; mã không áp được → {@code dropped}. */
    public static Result evaluate(Input in, Choice choice) {
        Map<Long, Candidate> byId = new HashMap<>();
        in.candidates().forEach(c -> byId.put(c.id(), c));
        List<Dropped> dropped = new ArrayList<>();
        Map<Long, Long> shopAlloc = new HashMap<>();
        Map<Long, Long> platformAlloc = new HashMap<>();
        Map<Long, Long> coinAlloc = new HashMap<>();
        Map<Long, Long> shopTotals = new LinkedHashMap<>();      // vendor → giảm voucher shop (cả FREESHIP shop)
        Map<Long, Long> shopFreeship = new HashMap<>();          // vendor → phần FREESHIP shop (đã trừ vào phí)
        Map<Long, Applied> shopApplied = new HashMap<>();
        Map<Long, Long> freeshipAlloc = new HashMap<>();
        boolean capped = false;

        // ----- Tầng 1: Shop -----
        for (ShopIn shop : in.shops()) {
            Long vid = choice.shopVouchers().get(shop.vendorUserId());
            if (vid == null) {
                continue;
            }
            Candidate c = byId.get(vid);
            if (c == null) {
                dropped.add(new Dropped(vid, null, IneligibleReason.DISABLED, 0));
                continue;
            }
            if (c.tier() != Tier.SHOP || c.vendorUserId() == null || c.vendorUserId() != shop.vendorUserId()) {
                dropped.add(new Dropped(c.id(), c.code(), IneligibleReason.SHOP_MISMATCH, 0));
                continue;
            }
            List<Line> shopLines = in.lines().stream().filter(l -> l.vendorUserId() == shop.vendorUserId()).toList();
            VoucherEligibility.Check chk = VoucherEligibility.check(c, shopLines, null);
            if (!chk.ok()) {
                dropped.add(new Dropped(c.id(), c.code(), chk.reason(), chk.missing()));
                continue;
            }
            long amount;
            if (c.isFreeship()) {
                amount = Math.min(VoucherEligibility.shippingDiscount(c, shop.shippingFee()), chk.base());
                if (amount <= 0) {
                    dropped.add(new Dropped(c.id(), c.code(), IneligibleReason.NO_SHIPPING_FEE, 0));
                    continue;
                }
                shopFreeship.put(shop.vendorUserId(), amount);
            } else {
                amount = VoucherEligibility.merchandiseDiscount(c, chk.base());
            }
            long[] shares = DiscountAllocator.allocate(amount, weights(chk.matching(), null));
            long given = put(chk.matching(), shares, shopAlloc);
            shopTotals.merge(shop.vendorUserId(), given, Long::sum);
            shopApplied.put(shop.vendorUserId(), new Applied(c, given));
        }

        // ----- Tầng 2: Sàn (trần 85% mỗi dòng) -----
        Applied platform = null;
        if (choice.platformVoucherId() != null) {
            Candidate c = byId.get(choice.platformVoucherId());
            if (c == null || c.tier() != Tier.PLATFORM) {
                dropped.add(new Dropped(choice.platformVoucherId(), c == null ? null : c.code(),
                        IneligibleReason.DISABLED, 0));
            } else {
                VoucherEligibility.Check chk = VoucherEligibility.check(c, in.lines(), shopAlloc);
                if (!chk.ok()) {
                    dropped.add(new Dropped(c.id(), c.code(), chk.reason(), chk.missing()));
                } else {
                    long amount = VoucherEligibility.merchandiseDiscount(c, chk.base());
                    long[] shares = DiscountAllocator.allocate(amount, weights(chk.matching(), shopAlloc));
                    long given = 0;
                    for (int k = 0; k < shares.length; k++) {
                        Line l = chk.matching().get(k);
                        long room = Math.max(0, DiscountAllocator.multiplyDivide(l.amount(), CAP_PERCENT, 100)
                                - shopAlloc.getOrDefault(l.cartItemId(), 0L));
                        long share = shares[k];
                        if (share > room) {
                            share = room;
                            capped = true;
                        }
                        if (share > 0) {
                            platformAlloc.merge(l.cartItemId(), share, Long::sum);
                            given += share;
                        }
                    }
                    if (given > 0) {
                        platform = new Applied(c, given);
                    } else {
                        dropped.add(new Dropped(c.id(), c.code(), amount > 0 ? IneligibleReason.STACKING_LIMIT
                                : IneligibleReason.NO_MATCHING_ITEMS, 0));
                    }
                }
            }
        }

        // ----- Tầng 3: Freeship sàn -----
        Applied freeship = null;
        if (choice.freeshipVoucherId() != null) {
            Candidate c = byId.get(choice.freeshipVoucherId());
            if (c == null || c.tier() != Tier.FREESHIP) {
                dropped.add(new Dropped(choice.freeshipVoucherId(), c == null ? null : c.code(),
                        IneligibleReason.DISABLED, 0));
            } else {
                Map<Long, Long> before = sum(shopAlloc, platformAlloc);
                VoucherEligibility.Check chk = VoucherEligibility.check(c, in.lines(), before);
                if (!chk.ok()) {
                    dropped.add(new Dropped(c.id(), c.code(), chk.reason(), chk.missing()));
                } else {
                    List<ShopIn> eligibleShops = in.shops().stream().filter(s -> chk.matching().stream()
                            .anyMatch(l -> l.vendorUserId() == s.vendorUserId())).toList();
                    long[] fees = eligibleShops.stream().mapToLong(s -> Math.max(0, s.shippingFee()
                            - shopFreeship.getOrDefault(s.vendorUserId(), 0L))).toArray();
                    long totalFee = 0;
                    for (long f : fees) {
                        totalFee += f;
                    }
                    long amount = VoucherEligibility.shippingDiscount(c, totalFee);
                    if (amount <= 0) {
                        dropped.add(new Dropped(c.id(), c.code(), IneligibleReason.NO_SHIPPING_FEE, 0));
                    } else {
                        long[] shares = DiscountAllocator.allocate(amount, fees);
                        for (int k = 0; k < shares.length; k++) {
                            if (shares[k] > 0) {
                                freeshipAlloc.put(eligibleShops.get(k).vendorUserId(), shares[k]);
                            }
                        }
                        freeship = new Applied(c, amount);
                    }
                }
            }
        }

        // ----- Điểm (≤ 50% tiền hàng sau voucher) -----
        Map<Long, Long> afterVoucher = sum(shopAlloc, platformAlloc);
        long[] coinWeights = weights(in.lines(), afterVoucher);
        long coinBase = 0;
        for (long w : coinWeights) {
            coinBase += w;
        }
        // Trần 50% tiền hàng sau voucher (API 6.8 `coins.max_usable` — không phụ thuộc số dư); dùng thật = min(số dư, trần)
        long coinMax = DiscountAllocator.multiplyDivide(coinBase, COIN_PERCENT, 100);
        long coinApplied = in.useCoins() ? Math.min(Math.max(0, in.coinBalance()), coinMax) : 0;
        long[] coinShares = DiscountAllocator.allocate(coinApplied, coinWeights);
        put(in.lines(), coinShares, coinAlloc);

        // ----- Tổng hợp -----
        List<LineShare> lineShares = new ArrayList<>();
        Map<Long, long[]> perShop = new LinkedHashMap<>();   // vendor → {shop, platform, coin}
        for (Line l : in.lines()) {
            long s = shopAlloc.getOrDefault(l.cartItemId(), 0L);
            long p = platformAlloc.getOrDefault(l.cartItemId(), 0L);
            long co = coinAlloc.getOrDefault(l.cartItemId(), 0L);
            lineShares.add(new LineShare(l.cartItemId(), s, p, co));
            long[] acc = perShop.computeIfAbsent(l.vendorUserId(), k -> new long[3]);
            acc[0] += s;
            acc[1] += p;
            acc[2] += co;
        }
        List<ShopShare> shopShares = new ArrayList<>();
        long voucherTotal = 0;
        for (ShopIn shop : in.shops()) {
            long[] acc = perShop.getOrDefault(shop.vendorUserId(), new long[3]);
            long fs = freeshipAlloc.getOrDefault(shop.vendorUserId(), 0L);
            shopShares.add(new ShopShare(shop.vendorUserId(), acc[0], acc[1], fs, acc[2],
                    shopApplied.get(shop.vendorUserId())));
            voucherTotal += acc[0] + acc[1] + fs;
        }
        Choice applied = new Choice(toChoiceMap(shopApplied), platform == null ? null : platform.voucher().id(),
                freeship == null ? null : freeship.voucher().id());
        return new Result(applied, shopShares, lineShares, platform, freeship, coinApplied, coinMax, capped, dropped,
                voucherTotal);
    }

    // ===================== bộ tốt nhất =====================

    /**
     * Bộ mã giảm nhiều nhất (D6): tầng Shop tối ưu độc lập từng shop; Sàn × Freeship thử mọi tổ hợp của ≤ 5 ứng viên mỗi
     * tầng (kể cả "không dùng"). Hòa → ít mã sàn tài trợ hơn, rồi id nhỏ hơn (ổn định).
     */
    public static Choice best(Input in) {
        Map<Long, Long> shopPick = new LinkedHashMap<>();
        for (ShopIn shop : in.shops()) {
            long bestAmount = 0;
            Candidate bestC = null;
            for (Candidate c : top(in, Tier.SHOP, shop.vendorUserId(), Choice.NONE)) {
                Result r = evaluate(in, new Choice(Map.of(shop.vendorUserId(), c.id()), null, null));
                long amount = r.dropped().isEmpty() ? r.voucherTotal() : 0;
                if (amount > bestAmount || (amount == bestAmount && amount > 0 && bestC != null && c.id() < bestC.id())) {
                    bestAmount = amount;
                    bestC = c;
                }
            }
            if (bestC != null) {
                shopPick.put(shop.vendorUserId(), bestC.id());
            }
        }
        Choice base = new Choice(shopPick, null, null);
        List<Long> platforms = new ArrayList<>();
        platforms.add(null);
        top(in, Tier.PLATFORM, null, base).forEach(c -> platforms.add(c.id()));
        List<Long> freeships = new ArrayList<>();
        freeships.add(null);
        top(in, Tier.FREESHIP, null, base).forEach(c -> freeships.add(c.id()));

        Map<Long, Candidate> byId = new HashMap<>();
        in.candidates().forEach(c -> byId.put(c.id(), c));
        Choice bestChoice = base;
        long bestTotal = evaluate(in, base).voucherTotal();
        int bestSponsored = 0;
        for (Long p : platforms) {
            for (Long f : freeships) {
                if (p == null && f == null) {
                    continue;
                }
                Choice ch = new Choice(shopPick, p, f);
                Result r = evaluate(in, ch);
                if (!r.dropped().isEmpty()) {
                    continue;
                }
                int sponsored = sponsored(byId, p) + sponsored(byId, f);
                if (r.voucherTotal() > bestTotal || (r.voucherTotal() == bestTotal && sponsored < bestSponsored)) {
                    bestTotal = r.voucherTotal();
                    bestChoice = ch;
                    bestSponsored = sponsored;
                }
            }
        }
        return bestChoice;
    }

    /** Ứng viên dùng được của một tầng (shop: của {@code vendorUserId}), sắp theo số giảm ước tính, tối đa 5. */
    static List<Candidate> top(Input in, Tier tier, Long vendorUserId, Choice context) {
        List<Candidate> pool = in.candidates().stream().filter(c -> c.tier() == tier && c.blocked() == null)
                .filter(c -> vendorUserId == null || (c.vendorUserId() != null && c.vendorUserId().equals(vendorUserId)))
                .toList();
        List<Map.Entry<Candidate, Long>> scored = new ArrayList<>();
        for (Candidate c : pool) {
            Choice ch = switch (tier) {
                case SHOP -> new Choice(Map.of(vendorUserId, c.id()), null, null);
                case PLATFORM -> new Choice(context.shopVouchers(), c.id(), null);
                case FREESHIP -> new Choice(context.shopVouchers(), null, c.id());
            };
            Result r = evaluate(in, ch);
            if (r.dropped().isEmpty()) {
                scored.add(Map.entry(c, r.voucherTotal()));
            }
        }
        scored.sort(Comparator.<Map.Entry<Candidate, Long>>comparingLong(Map.Entry::getValue).reversed()
                .thenComparing(e -> -e.getKey().priority()).thenComparingLong(e -> e.getKey().id()));
        return scored.stream().limit(MAX_CANDIDATES).map(Map.Entry::getKey).toList();
    }

    /** Số giảm ước tính của {@code candidate} nếu thay vào bộ {@code current} (Picker 6.9). */
    public static Optional<Long> estimate(Input in, Choice current, Candidate candidate, long vendorUserId) {
        Choice ch = switch (candidate.tier()) {
            case SHOP -> {
                Map<Long, Long> m = new LinkedHashMap<>(current.shopVouchers());
                m.put(vendorUserId, candidate.id());
                yield new Choice(m, current.platformVoucherId(), current.freeshipVoucherId());
            }
            case PLATFORM -> new Choice(current.shopVouchers(), candidate.id(), current.freeshipVoucherId());
            case FREESHIP -> new Choice(current.shopVouchers(), current.platformVoucherId(), candidate.id());
        };
        Result r = evaluate(in, ch);
        if (r.dropped().stream().anyMatch(d -> d.voucherId() == candidate.id())) {
            return Optional.empty();
        }
        return Optional.of(switch (candidate.tier()) {
            case SHOP -> r.shops().stream().filter(s -> s.vendorUserId() == vendorUserId)
                    .mapToLong(ShopShare::shop).sum();
            case PLATFORM -> r.platform() == null ? 0L : r.platform().discount();
            case FREESHIP -> r.freeship() == null ? 0L : r.freeship().discount();
        });
    }

    // ===================== tiện ích =====================

    private static int sponsored(Map<Long, Candidate> byId, Long id) {
        Candidate c = id == null ? null : byId.get(id);
        return c != null && c.fundedBy() == FundingParty.PLATFORM ? 1 : 0;
    }

    private static long[] weights(List<Line> lines, Map<Long, Long> already) {
        long[] w = new long[lines.size()];
        for (int k = 0; k < w.length; k++) {
            Line l = lines.get(k);
            w[k] = Math.max(0, l.amount() - (already == null ? 0 : already.getOrDefault(l.cartItemId(), 0L)));
        }
        return w;
    }

    private static long put(List<Line> lines, long[] shares, Map<Long, Long> into) {
        long given = 0;
        for (int k = 0; k < shares.length; k++) {
            if (shares[k] > 0) {
                into.merge(lines.get(k).cartItemId(), shares[k], Long::sum);
                given += shares[k];
            }
        }
        return given;
    }

    private static Map<Long, Long> sum(Map<Long, Long> a, Map<Long, Long> b) {
        Map<Long, Long> out = new HashMap<>(a);
        b.forEach((k, v) -> out.merge(k, v, Long::sum));
        return out;
    }

    private static Map<Long, Long> toChoiceMap(Map<Long, Applied> shopApplied) {
        Map<Long, Long> out = new LinkedHashMap<>();
        shopApplied.forEach((vendor, a) -> out.put(vendor, a.voucher().id()));
        return out;
    }
}
