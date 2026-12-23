package com.genie.promotion.stacking.application;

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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Bộ tính xếp chồng voucher 3 tầng + Điểm (UC-PRO-04, UC-PRO-10; plan C6 N2, N4, N5, D3, D5, D6, D9) — hàm thuần, dùng
 * chung cho xem trước (6.8), Voucher Picker (6.9) và đặt hàng (6.10).
 * <ol>
 *   <li>Tầng 1 — Shop: ≤ 1 mã / shop, trên tiền hàng hợp lệ của shop.</li>
 *   <li>Tầng 2 — Sàn: ≤ 1 mã, đơn tối thiểu tính trên tiền hàng sau tầng 1; phân bổ theo dòng.</li>
 *   <li>Tầng 3 — Freeship sàn: ≤ 1 mã, trừ vào phí ship còn lại, chia theo phí của từng shop, không vượt phí thật; shop đã
 *       tự miễn ship thì bỏ qua, kể cả tiền hàng của shop đó khi xét đơn tối thiểu.</li>
 *   <li>Điểm: {@code N = min(số dư, ⌊50% × (tiền hàng − voucher Shop − voucher Sàn)⌋)}, 1 Điểm = 1₫, phân bổ theo dòng.</li>
 * </ol>
 * Hai giới hạn chung (policy 4.5; {@code capped} = có voucher bị cắt): <b>Shop + Sàn ≤ 85%</b> thành tiền mỗi dòng (cắt
 * Sàn trước, Shop một mình cũng không vượt) và <b>Price Floor</b>: tiền hàng cả phiên sau voucher và Điểm còn ít nhất
 * {@code min(minNetGoods, tiền hàng)} — cắt lần lượt Điểm → Sàn → Shop rồi mới chia xuống dòng.
 */
public final class StackingEngine {

    /** Trần tổng giảm tầng 1 + 2 trên thành tiền mỗi dòng (%). */
    static final int CAP_PERCENT = 85;
    /** Điểm dùng tối đa trên tiền hàng sau voucher (%). */
    static final int COIN_PERCENT = 50;
    /** Số ứng viên tối đa mỗi tầng khi tìm bộ tốt nhất (D6). */
    static final int MAX_CANDIDATES = 5;
    /** Số tổ hợp tối đa thử vét cạn; hơn thế thì cải thiện lần lượt từng shop (giỏ nhiều shop). */
    static final long MAX_EXHAUSTIVE = 2_000;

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
            long amount = VoucherEligibility.merchandiseDiscount(c, chk.base());
            long[] shares = DiscountAllocator.allocate(amount, weights(chk.matching(), null));
            capped |= capToRoom(chk.matching(), shares, Map.of());
            long given = put(chk.matching(), shares, shopAlloc);
            if (given <= 0) {
                dropped.add(new Dropped(c.id(), c.code(), IneligibleReason.STACKING_LIMIT, 0));
                continue;
            }
            shopApplied.put(shop.vendorUserId(), new Applied(c, given));
        }
        long subtotal = 0;
        for (Line l : in.lines()) {
            subtotal += l.amount();
        }
        long floor = Math.min(Math.max(0, in.minNetGoods()), subtotal);
        long over = floor - (subtotal - total(shopAlloc));
        if (over > 0) {   // chỉ xảy ra khi tiền hàng cả phiên rất nhỏ (< ~6.700₫)
            capped = true;
            cutShops(in, over, shopAlloc, shopApplied, dropped);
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
                    capped |= capToRoom(chk.matching(), shares, shopAlloc);
                    long wanted = java.util.Arrays.stream(shares).sum();
                    long room = Math.max(0, subtotal - total(shopAlloc) - floor);
                    if (wanted > room) {
                        capped = true;
                        shares = DiscountAllocator.allocate(room, shares);
                    }
                    long given = put(chk.matching(), shares, platformAlloc);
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
                Set<Long> selfFree = new java.util.HashSet<>();
                in.shops().stream().filter(ShopIn::freeByShop).forEach(s -> selfFree.add(s.vendorUserId()));
                List<Line> payable = in.lines().stream().filter(l -> !selfFree.contains(l.vendorUserId())).toList();
                VoucherEligibility.Check chk = VoucherEligibility.check(c, payable, before);
                if (!chk.ok() && c.blocked() == null && chk.matching().isEmpty()
                        && in.lines().stream().anyMatch(l -> VoucherEligibility.inScope(c, l))) {
                    dropped.add(new Dropped(c.id(), c.code(), IneligibleReason.SHOP_ALREADY_FREESHIP, 0));
                } else if (!chk.ok()) {
                    dropped.add(new Dropped(c.id(), c.code(), chk.reason(), chk.missing()));
                } else {
                    List<ShopIn> eligibleShops = in.shops().stream().filter(s -> chk.matching().stream()
                            .anyMatch(l -> l.vendorUserId() == s.vendorUserId())).toList();
                    long[] fees = eligibleShops.stream().mapToLong(s -> Math.max(0, s.shippingFee())).toArray();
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
        // Trần 50% tiền hàng sau voucher, chừa lại Price Floor (API 6.8 `coins.max_usable` — không phụ thuộc số dư); dùng
        // thật = min(số dư, trần)
        long coinMax = Math.max(0, Math.min(DiscountAllocator.multiplyDivide(coinBase, COIN_PERCENT, 100),
                coinBase - floor));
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
     * Bộ mã có tổng giảm lớn nhất, tính cả phí ship (policy 4.6). Voucher shop làm giảm tiền hàng nên có thể khiến mã sàn /
     * freeship rớt đơn tối thiểu — vì vậy phải so cả bộ, không chọn từng tầng riêng. Mỗi tầng xét ≤ 5 ứng viên và "không
     * dùng"; giỏ ít shop thử vét cạn, giỏ nhiều shop cải thiện lần lượt từng shop từ hai điểm xuất phát tới khi không tăng
     * nữa. Hòa → ít mã sàn hơn, rồi ít mã shop hơn, rồi id nhỏ hơn (ổn định).
     */
    public static Choice best(Input in) {
        Map<Long, List<Long>> shopOptions = new LinkedHashMap<>();
        Map<Long, Long> independent = new LinkedHashMap<>();
        for (ShopIn shop : in.shops()) {
            List<Candidate> top = top(in, Tier.SHOP, shop.vendorUserId(), Choice.NONE);
            if (!top.isEmpty()) {
                List<Long> options = new ArrayList<>();
                options.add(null);
                top.forEach(c -> options.add(c.id()));
                shopOptions.put(shop.vendorUserId(), options);
                independent.put(shop.vendorUserId(), top.get(0).id());
            }
        }
        Choice base = new Choice(independent, null, null);
        List<Long> platforms = tierOptions(in, Tier.PLATFORM, base);
        List<Long> freeships = tierOptions(in, Tier.FREESHIP, base);

        // Chỉ giữ ứng viên lọt vòng trong để mỗi lần tính nhẹ hơn
        Set<Long> kept = new java.util.HashSet<>();
        shopOptions.values().forEach(kept::addAll);
        kept.addAll(platforms);
        kept.addAll(freeships);
        Input small = new Input(in.lines(), in.shops(), in.candidates().stream().filter(c -> kept.contains(c.id()))
                .toList(), 0, false, in.minNetGoods());

        long combos = (long) platforms.size() * freeships.size();
        for (List<Long> o : shopOptions.values()) {
            combos = Math.min(MAX_EXHAUSTIVE + 1, combos * o.size());
        }
        // Mỗi mã giảm nhiều nhất khi đứng riêng (mã khác, trần 85 % và Price Floor chỉ làm giảm bớt) → tổng số giảm khi
        // đứng riêng là cận trên của mọi bộ
        long shopMax = 0;
        for (Map.Entry<Long, Long> e : independent.entrySet()) {
            shopMax += evaluate(small, new Choice(Map.of(e.getKey(), e.getValue()), null, null)).voucherTotal();
        }
        Scored best = score(small, Choice.NONE);
        List<Scored> pairs = new ArrayList<>();
        for (Long p : platforms) {
            for (Long f : freeships) {
                Scored plain = score(small, new Choice(Map.of(), p, f));
                if (plain != null) {   // null = không đủ điều kiện ngay cả khi chưa dùng voucher shop nào
                    pairs.add(plain);
                }
            }
        }
        pairs.sort(Comparator.comparingLong((Scored s) -> -s.total()));
        for (Scored plain : pairs) {
            if (plain.total() + shopMax < best.total()) {
                break;   // các cặp còn lại có cận trên thấp hơn bộ đang có
            }
            Long p = plain.choice().platformVoucherId();
            Long f = plain.choice().freeshipVoucherId();
            best = better(best, plain);
            if (combos <= MAX_EXHAUSTIVE) {
                best = exhaustive(small, p, f, new ArrayList<>(shopOptions.entrySet()), 0, new LinkedHashMap<>(), best);
            } else {
                best = better(best, improve(small, plain, shopOptions));
                best = better(best, improve(small, score(small, new Choice(independent, p, f)), shopOptions));
            }
        }
        return best.choice();
    }

    private record Scored(Choice choice, long total) {
    }

    /** {@code null} khi có mã không áp được. */
    private static Scored score(Input in, Choice ch) {
        Result r = evaluate(in, ch);
        return r.dropped().isEmpty() ? new Scored(ch, r.voucherTotal()) : null;
    }

    private static Scored better(Scored a, Scored b) {
        if (a == null || b == null) {
            return a == null ? b : a;
        }
        if (a.total() != b.total()) {
            return a.total() > b.total() ? a : b;
        }
        int byCount = Integer.compare(platformCount(a.choice()), platformCount(b.choice()));
        if (byCount == 0) {
            byCount = Integer.compare(a.choice().shopVouchers().size(), b.choice().shopVouchers().size());
        }
        if (byCount == 0) {
            byCount = Long.compare(idSum(a.choice()), idSum(b.choice()));
        }
        return byCount <= 0 ? a : b;
    }

    private static int platformCount(Choice c) {
        return (c.platformVoucherId() == null ? 0 : 1) + (c.freeshipVoucherId() == null ? 0 : 1);
    }

    private static long idSum(Choice c) {
        return c.shopVouchers().values().stream().mapToLong(Long::longValue).sum()
                + (c.platformVoucherId() == null ? 0 : c.platformVoucherId())
                + (c.freeshipVoucherId() == null ? 0 : c.freeshipVoucherId());
    }

    private static Scored exhaustive(Input in, Long p, Long f, List<Map.Entry<Long, List<Long>>> shops, int at,
                                     Map<Long, Long> picked, Scored best) {
        if (at == shops.size()) {
            return picked.isEmpty() ? best : better(best, score(in, new Choice(picked, p, f)));
        }
        long vendor = shops.get(at).getKey();
        for (Long id : shops.get(at).getValue()) {
            if (id == null) {
                picked.remove(vendor);
            } else {
                picked.put(vendor, id);
            }
            best = exhaustive(in, p, f, shops, at + 1, picked, best);
        }
        picked.remove(vendor);
        return best;
    }

    /** Đổi lần lượt voucher của từng shop, giữ thay đổi làm tổng giảm tăng, tới khi một vòng không tăng nữa. */
    private static Scored improve(Input in, Scored start, Map<Long, List<Long>> shopOptions) {
        Scored cur = start;
        boolean changed = cur != null;
        while (changed) {
            changed = false;
            for (Map.Entry<Long, List<Long>> e : shopOptions.entrySet()) {
                for (Long id : e.getValue()) {
                    if (java.util.Objects.equals(cur.choice().shopVouchers().get(e.getKey()), id)) {
                        continue;
                    }
                    Map<Long, Long> m = new LinkedHashMap<>(cur.choice().shopVouchers());
                    if (id == null) {
                        m.remove(e.getKey());
                    } else {
                        m.put(e.getKey(), id);
                    }
                    Scored next = score(in, new Choice(m, cur.choice().platformVoucherId(),
                            cur.choice().freeshipVoucherId()));
                    if (next != null && next.total() > cur.total()) {
                        cur = next;
                        changed = true;
                    }
                }
            }
        }
        return cur;
    }

    /** "Không dùng" + ứng viên mạnh nhất khi chưa có voucher shop và khi mỗi shop dùng mã tốt nhất của mình. */
    private static List<Long> tierOptions(Input in, Tier tier, Choice base) {
        Set<Long> ids = new LinkedHashSet<>();
        ids.add(null);
        top(in, tier, null, Choice.NONE).forEach(c -> ids.add(c.id()));
        top(in, tier, null, base).forEach(c -> ids.add(c.id()));
        return new ArrayList<>(ids);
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

    /** Cắt {@code shares} để mỗi dòng không giảm quá 85% thành tiền ({@code already} = đã giảm ở tầng trước). */
    private static boolean capToRoom(List<Line> lines, long[] shares, Map<Long, Long> already) {
        boolean cut = false;
        for (int k = 0; k < shares.length; k++) {
            Line l = lines.get(k);
            long room = Math.max(0, DiscountAllocator.multiplyDivide(l.amount(), CAP_PERCENT, 100)
                    - already.getOrDefault(l.cartItemId(), 0L));
            if (shares[k] > room) {
                shares[k] = room;
                cut = true;
            }
        }
        return cut;
    }

    /**
     * Bớt {@code cut} khỏi voucher shop của phiên (Price Floor), bắt đầu từ mã đang giảm nhiều nhất, hòa thì id nhỏ hơn
     * (policy thanh toán tối thiểu 5.1).
     */
    private static void cutShops(Input in, long cut, Map<Long, Long> shopAlloc, Map<Long, Applied> applied,
                                 List<Dropped> dropped) {
        List<Map.Entry<Long, Applied>> order = new ArrayList<>(applied.entrySet());
        order.sort(Comparator.<Map.Entry<Long, Applied>>comparingLong(e -> -e.getValue().discount())
                .thenComparingLong(e -> e.getValue().voucher().id()));
        long rest = cut;
        for (Map.Entry<Long, Applied> e : order) {
            if (rest <= 0) {
                return;
            }
            Candidate c = e.getValue().voucher();
            long left = Math.max(0, e.getValue().discount() - rest);
            rest -= e.getValue().discount() - left;
            List<Line> lines = in.lines().stream().filter(l -> l.vendorUserId() == e.getKey()).toList();
            long[] kept = DiscountAllocator.allocate(left,
                    lines.stream().mapToLong(l -> shopAlloc.getOrDefault(l.cartItemId(), 0L)).toArray());
            lines.forEach(l -> shopAlloc.remove(l.cartItemId()));
            put(lines, kept, shopAlloc);
            if (left > 0) {
                applied.put(e.getKey(), new Applied(c, left));
            } else {
                applied.remove(e.getKey());
                dropped.add(new Dropped(c.id(), c.code(), IneligibleReason.STACKING_LIMIT, 0));
            }
        }
    }

    private static long total(Map<Long, Long> alloc) {
        long t = 0;
        for (long v : alloc.values()) {
            t += v;
        }
        return t;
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
