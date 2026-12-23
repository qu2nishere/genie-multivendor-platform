package com.genie.promotion.stacking.application;

import com.genie.common.domain.FundingParty;
import com.genie.promotion.voucher.domain.DiscountType;
import com.genie.promotion.voucher.domain.VoucherScope;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Kiểu dữ liệu thuần của bộ tính xếp chồng voucher (plan C6 X02) — không phụ thuộc CSDL / Spring. */
public final class StackingModel {

    private StackingModel() {
    }

    /**
     * Một dòng hàng. {@code categoryPath} = ngành của sản phẩm + mọi ngành cha (mã theo ngành cha áp cho ngành con);
     * {@code amount} = thành tiền dòng (VND).
     */
    public record Line(long cartItemId, long vendorUserId, long productId, Set<Long> categoryPath, long amount) {
    }

    /**
     * Một shop trong giỏ. {@code shippingFee} = phí ship khách trả (sau khi shop tự miễn, 0 khi chưa có địa chỉ).
     * {@code freeByShop} = shop đã tự miễn trọn phí ship → Freeship Voucher bỏ qua cả shop này (policy 5.3 bước 3).
     */
    public record ShopIn(long vendorUserId, long shopId, long shippingFee, boolean freeByShop) {
    }

    /**
     * Một voucher ứng viên đã nạp đủ dữ liệu. {@code value} = % (PERCENTAGE) hoặc số tiền (FIXED_AMOUNT); FREESHIP dùng
     * {@code maxCap} ({@code null} / 0 = hỗ trợ toàn bộ phí ship). {@code blocked} khác {@code null} = không dùng được vì
     * trạng thái / lượt / Kho (biết trước khi nhìn giỏ).
     */
    public record Candidate(long id, String code, Tier tier, Long vendorUserId, DiscountType discountType, long value,
                            Long maxCap, long minOrder, FundingParty fundedBy, VoucherScope scope,
                            Set<Long> categoryIds, Set<Long> productIds, Set<Long> excludedCategoryIds,
                            Set<Long> excludedProductIds, IneligibleReason blocked, boolean saved, int priority,
                            Set<Long> vendorIds, Set<Long> excludedVendorIds) {

        public Candidate {
            categoryIds = categoryIds == null ? Set.of() : Set.copyOf(categoryIds);
            productIds = productIds == null ? Set.of() : Set.copyOf(productIds);
            excludedCategoryIds = excludedCategoryIds == null ? Set.of() : Set.copyOf(excludedCategoryIds);
            excludedProductIds = excludedProductIds == null ? Set.of() : Set.copyOf(excludedProductIds);
            vendorIds = vendorIds == null ? Set.of() : Set.copyOf(vendorIds);
            excludedVendorIds = excludedVendorIds == null ? Set.of() : Set.copyOf(excludedVendorIds);
        }

        /** Voucher không giới hạn shop. */
        public Candidate(long id, String code, Tier tier, Long vendorUserId, DiscountType discountType, long value,
                         Long maxCap, long minOrder, FundingParty fundedBy, VoucherScope scope, Set<Long> categoryIds,
                         Set<Long> productIds, Set<Long> excludedCategoryIds, Set<Long> excludedProductIds,
                         IneligibleReason blocked, boolean saved, int priority) {
            this(id, code, tier, vendorUserId, discountType, value, maxCap, minOrder, fundedBy, scope, categoryIds,
                    productIds, excludedCategoryIds, excludedProductIds, blocked, saved, priority, Set.of(), Set.of());
        }

        /** Voucher (shop hoặc sàn) giảm phí vận chuyển. */
        public boolean isFreeship() {
            return discountType == DiscountType.FREESHIP;
        }
    }

    /** Bộ mã được chọn: {@code shopVouchers} theo {@code vendorUserId}. */
    public record Choice(Map<Long, Long> shopVouchers, Long platformVoucherId, Long freeshipVoucherId) {

        public static final Choice NONE = new Choice(Map.of(), null, null);

        public Choice {
            shopVouchers = shopVouchers == null ? Map.of() : Map.copyOf(shopVouchers);
        }
    }

    /** Đầu vào một lần tính. {@code minNetGoods} = tiền hàng tối thiểu còn lại của cả phiên (Price Floor — policy 4.5). */
    public record Input(List<Line> lines, List<ShopIn> shops, List<Candidate> candidates, int coinBalance,
                        boolean useCoins, long minNetGoods) {
    }

    /** Một mã đã áp và tổng số tiền giảm của nó. */
    public record Applied(Candidate voucher, long discount) {
    }

    /** Một mã được chọn mà không áp được. */
    public record Dropped(long voucherId, String code, IneligibleReason reason, long missing) {
    }

    /** Phần giảm của một dòng. */
    public record LineShare(long cartItemId, long shop, long platform, long coin) {
    }

    /** Tổng giảm của một shop. {@code shopVoucher} = mã shop đã áp (có thể {@code null}). */
    public record ShopShare(long vendorUserId, long shop, long platform, long freeship, long coin, Applied shopVoucher) {
    }

    /**
     * Kết quả. {@code voucherTotal} = tổng giảm từ voucher (không tính Điểm) — dùng so bộ tốt nhất. {@code coinMax} = trần
     * Điểm của đơn (50% tiền hàng sau voucher, chừa lại Price Floor — API 6.8 {@code max_usable}, không phụ thuộc số dư); {@code coinApplied} =
     * min(số dư, trần) khi bật dùng Điểm.
     */
    public record Result(Choice choice, List<ShopShare> shops, List<LineShare> lines, Applied platform,
                         Applied freeship, long coinApplied, long coinMax, boolean capped, List<Dropped> dropped,
                         long voucherTotal) {
    }
}
