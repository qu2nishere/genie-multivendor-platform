package com.genie.promotion.stacking.application;

import com.genie.common.domain.VoucherType;
import com.genie.order.checkout.application.CheckoutDiscountPolicy.LineAmount;
import com.genie.order.checkout.application.CheckoutDiscountPolicy.ShopAmount;
import com.genie.promotion.coin.application.CoinFacade;
import com.genie.promotion.stacking.application.StackingModel.Candidate;
import com.genie.promotion.stacking.application.StackingModel.Input;
import com.genie.promotion.stacking.application.StackingModel.Line;
import com.genie.promotion.stacking.application.StackingModel.ShopIn;
import com.genie.promotion.voucher.application.VoucherManagementService;
import com.genie.promotion.voucher.application.VoucherReadModel;
import com.genie.promotion.voucher.application.VoucherScopes;
import com.genie.promotion.voucher.domain.DiscountType;
import com.genie.promotion.voucher.domain.Voucher;
import com.genie.promotion.voucher.domain.VoucherRepository;
import com.genie.promotion.voucher.domain.VoucherStatus;
import com.genie.promotion.voucher.domain.VoucherStatusSql;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Nạp dữ liệu cho bộ tính theo LÔ (plan C6 X03.02): dòng hàng + đường ngành, voucher ứng viên (Kho của khách + voucher shop
 * công khai của các shop trong giỏ + voucher sàn / freeship công khai + mã đã chọn / nhập), phạm vi, lượt đã dùng, số dư
 * Điểm. Lý do "biết trước" (trạng thái, lượt, Kho) đặt vào {@link Candidate#blocked()} (D4).
 */
@Component
public class CandidateLoader {

    private static final String LIVE = "(" + VoucherStatusSql.ACTIVE + " OR " + VoucherStatusSql.SCHEDULED + ")";

    private final NamedParameterJdbcTemplate jdbc;
    private final VoucherRepository vouchers;
    private final VoucherScopes scopes;
    private final VoucherReadModel readModel;
    private final VoucherManagementService management;
    private final CoinFacade coins;
    private final long minNetGoods;

    public CandidateLoader(NamedParameterJdbcTemplate jdbc, VoucherRepository vouchers, VoucherScopes scopes,
                           VoucherReadModel readModel, VoucherManagementService management, CoinFacade coins,
                           @Value("${genie.checkout.min-net-goods:1000}") long minNetGoods) {
        this.jdbc = jdbc;
        this.vouchers = vouchers;
        this.scopes = scopes;
        this.readModel = readModel;
        this.management = management;
        this.coins = coins;
        this.minNetGoods = minNetGoods;
    }

    /** Dữ liệu đã nạp. {@code shopIdToVendor}: {@code vendor_profiles.id → users.id} của các shop trong giỏ. */
    public record Loaded(List<Line> lines, List<ShopIn> shops, List<Candidate> candidates, int coinBalance,
                         Map<Long, Long> shopIdToVendor, Map<Long, Voucher> vouchersById, long minNetGoods) {

        /** {@code coinLimit}: số Điểm tối đa khách muốn dùng ({@code null} = theo số dư). */
        public Input input(boolean useCoins, Long coinLimit) {
            int usable = coinLimit == null ? coinBalance : (int) Math.max(0, Math.min(coinBalance, coinLimit));
            return new Input(lines, shops, candidates, usable, useCoins, minNetGoods);
        }
    }

    /**
     * @param extraIds mã khách đã chọn (luôn nạp để báo lý do khi không dùng được)
     * @param code     mã nhập tay ở Picker (có thể {@code null})
     */
    public Loaded load(long userId, List<ShopAmount> shops, Collection<Long> extraIds, String code, OffsetDateTime now) {
        List<ShopIn> shopIns = new ArrayList<>();
        Map<Long, Long> shopIdToVendor = new HashMap<>();
        Set<Long> categoryIds = new HashSet<>();
        for (ShopAmount s : shops) {
            shopIns.add(new ShopIn(s.vendorUserId(), s.shopId(), s.shippingFee(), s.freeByShop()));
            shopIdToVendor.put(s.shopId(), s.vendorUserId());
            s.lines().stream().map(LineAmount::categoryId).filter(java.util.Objects::nonNull).forEach(categoryIds::add);
        }
        Map<Long, Set<Long>> paths = categoryPaths(categoryIds);
        List<Line> lines = new ArrayList<>();
        for (ShopAmount s : shops) {
            for (LineAmount l : s.lines()) {
                Set<Long> path = l.categoryId() == null ? Set.of() : paths.getOrDefault(l.categoryId(), Set.of(l.categoryId()));
                lines.add(new Line(l.cartItemId(), s.vendorUserId(), l.productId(), path, l.amount()));
            }
        }

        Set<Long> ids = new LinkedHashSet<>(extraIds == null ? List.of() : extraIds);
        MapSqlParameterSource p = new MapSqlParameterSource("uid", userId).addValue("now", Timestamp.from(now.toInstant()));
        ids.addAll(jdbc.queryForList("SELECT voucher_id FROM user_vouchers WHERE user_id = :uid", p, Long.class));
        Set<Long> vendors = shopIdToVendor.values().stream().collect(java.util.stream.Collectors.toSet());
        if (!vendors.isEmpty()) {
            ids.addAll(jdbc.queryForList("SELECT v.id FROM vouchers v WHERE v.type = 'SHOP' AND v.vendor_id IN (:vendors) AND "
                    + LIVE + " LIMIT 200", new MapSqlParameterSource(p.getValues()).addValue("vendors", vendors), Long.class));
        }
        ids.addAll(jdbc.queryForList("SELECT v.id FROM vouchers v WHERE v.type IN ('PLATFORM', 'FREESHIP') AND " + LIVE
                + " ORDER BY v.priority DESC, v.valid_to ASC LIMIT 100", p, Long.class));
        if (code != null && !code.isBlank()) {
            vouchers.findByCode(code.trim().toUpperCase(Locale.ROOT)).ifPresent(v -> ids.add(v.getId()));
        }

        Map<Long, Voucher> byId = new HashMap<>();
        vouchers.findAllById(ids).forEach(v -> byId.put(v.getId(), v));
        Map<Long, VoucherScopes.Sets> sets = scopes.ofMany(byId.keySet());
        Map<Long, VoucherReadModel.Usage> usages = readModel.usagesOf(userId, byId.keySet());
        Set<Long> saved = readModel.savedAmong(userId, byId.keySet());
        Set<Long> owners = readModel.visibleOwners(byId.values().stream().map(Voucher::getVendorId)
                .filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.toSet()));
        Set<String> coinRewards = management.coinRewardCodes();

        List<Candidate> candidates = new ArrayList<>();
        for (Long id : ids) {
            Voucher v = byId.get(id);
            if (v == null) {
                continue;
            }
            VoucherReadModel.Usage used = usages.get(id);
            boolean isCoinReward = coinRewards.contains(v.getCode().toUpperCase(Locale.ROOT));
            IneligibleReason blocked = blockedReason(v, now, used == null ? 0 : used.count(), saved.contains(id),
                    isCoinReward, v.getVendorId() == null || owners.contains(v.getVendorId()));
            candidates.add(toCandidate(v, sets.getOrDefault(id, null), blocked, saved.contains(id)));
        }
        return new Loaded(lines, shopIns, candidates, coins.balanceOf(userId), shopIdToVendor, byId, minNetGoods);
    }

    /** Lý do không dùng được biết trước khi nhìn giỏ (thứ tự ưu tiên như khách thấy). */
    static IneligibleReason blockedReason(Voucher v, OffsetDateTime now, int usedByUser, boolean saved,
                                          boolean coinReward, boolean shopVisible) {
        if (!shopVisible || (v.getType() == VoucherType.SHOP && v.getDiscountType() == DiscountType.FREESHIP)) {
            return IneligibleReason.DISABLED;   // shop không còn voucher freeship (policy 5.2) — mã cũ chỉ để đọc
        }
        VoucherStatus st = v.status(now);
        switch (st) {
            case DISABLED:
                return IneligibleReason.DISABLED;
            case SCHEDULED:
                return IneligibleReason.NOT_STARTED;
            case ENDED:
                if (!now.isBefore(v.getValidTo())) return IneligibleReason.EXPIRED;
                if (v.budgetExhausted()) return IneligibleReason.BUDGET_EXHAUSTED;
                return IneligibleReason.OUT_OF_QUOTA;
            default:
                break;
        }
        if (v.getUsagePerUser() != null && usedByUser >= v.getUsagePerUser()) {
            return IneligibleReason.USER_LIMIT_REACHED;
        }
        if (coinReward && !saved) {
            return IneligibleReason.NOT_IN_WALLET;
        }
        return null;
    }

    static Candidate toCandidate(Voucher v, VoucherScopes.Sets s, IneligibleReason blocked, boolean saved) {
        Tier tier = v.getType() == VoucherType.SHOP ? Tier.SHOP
                : v.getType() == VoucherType.FREESHIP ? Tier.FREESHIP : Tier.PLATFORM;
        return new Candidate(v.getId(), v.getCode(), tier, v.getVendorId(), v.getDiscountType(),
                v.getDiscountValue() == null ? 0 : v.getDiscountValue().longValue(),
                v.getMaxDiscountCap() == null ? null : v.getMaxDiscountCap().longValue(),
                v.getMinOrderValue() == null ? 0 : v.getMinOrderValue().longValue(), v.getSponsorType(), v.getScope(),
                s == null ? Set.of() : s.categoryIds(), s == null ? Set.of() : s.productIds(),
                s == null ? Set.of() : s.excludedCategoryIds(), s == null ? Set.of() : s.excludedProductIds(), blocked,
                saved, v.getPriority() == null ? 0 : v.getPriority(), s == null ? Set.of() : s.vendorIds(),
                s == null ? Set.of() : s.excludedVendorIds());
    }

    /** Ngành → {ngành, mọi ngành cha} (CTE đệ quy một câu). */
    Map<Long, Set<Long>> categoryPaths(Set<Long> categoryIds) {
        Map<Long, Set<Long>> out = new HashMap<>();
        if (categoryIds.isEmpty()) {
            return out;
        }
        jdbc.query("""
                WITH RECURSIVE up(start_id, id, parent_id, depth) AS (
                    SELECT c.id, c.id, c.parent_id, 0 FROM categories c WHERE c.id IN (:ids)
                    UNION ALL
                    SELECT up.start_id, p.id, p.parent_id, up.depth + 1 FROM categories p JOIN up ON p.id = up.parent_id
                    WHERE up.depth < 10)
                SELECT start_id, id FROM up""", new MapSqlParameterSource("ids", categoryIds),
                rs -> { out.computeIfAbsent(rs.getLong(1), k -> new HashSet<>()).add(rs.getLong(2)); });
        return out;
    }
}
