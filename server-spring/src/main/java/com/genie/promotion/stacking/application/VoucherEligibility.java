package com.genie.promotion.stacking.application;

import com.genie.promotion.stacking.application.StackingModel.Candidate;
import com.genie.promotion.stacking.application.StackingModel.Line;
import com.genie.promotion.voucher.domain.DiscountType;
import com.genie.promotion.voucher.domain.VoucherScope;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Kiểm một voucher với giỏ (UC-PRO-04 b2; plan C6 D4) — đầu vào là dữ liệu đã nạp, không gọi CSDL. Trả lý do + số còn
 * thiếu khi chưa đạt đơn tối thiểu.
 */
public final class VoucherEligibility {

    private VoucherEligibility() {
    }

    /**
     * Kết quả kiểm. {@code matching} = dòng thuộc phạm vi; {@code base} = Σ (thành tiền − phần đã giảm ở tầng trước) của các
     * dòng đó.
     */
    public record Check(IneligibleReason reason, long missing, List<Line> matching, long base) {

        public boolean ok() {
            return reason == null;
        }
    }

    /** Shop của dòng có thuộc phạm vi shop của voucher sàn; vừa được chọn vừa bị loại → bị loại (policy 5.3 bước 2). */
    static boolean vendorInScope(Candidate c, Line l) {
        return !c.excludedVendorIds().contains(l.vendorUserId())
                && (c.vendorIds().isEmpty() || c.vendorIds().contains(l.vendorUserId()));
    }

    /** Dòng có thuộc phạm vi của voucher (shop, ngành / sản phẩm, loại trừ). */
    public static boolean inScope(Candidate c, Line l) {
        if (c.tier() == Tier.SHOP && (c.vendorUserId() == null || c.vendorUserId() != l.vendorUserId())) {
            return false;
        }
        if (!vendorInScope(c, l)) {
            return false;
        }
        if (c.excludedProductIds().contains(l.productId())) {
            return false;
        }
        for (Long cat : l.categoryPath()) {
            if (c.excludedCategoryIds().contains(cat)) {
                return false;
            }
        }
        VoucherScope scope = c.scope() == null ? VoucherScope.ALL : c.scope();
        return switch (scope) {
            case ALL -> true;
            case PRODUCT -> c.productIds().contains(l.productId());
            case CATEGORY -> l.categoryPath().stream().anyMatch(c.categoryIds()::contains);
        };
    }

    /**
     * @param already {@code cartItemId → số đã giảm ở tầng trước} (null = chưa giảm gì)
     */
    public static Check check(Candidate c, List<Line> lines, Map<Long, Long> already) {
        if (c.blocked() != null) {
            return new Check(c.blocked(), 0, List.of(), 0);
        }
        List<Line> matching = new ArrayList<>();
        long base = 0;
        boolean shopPresent = false;
        for (Line l : lines) {
            if (c.tier() == Tier.SHOP && c.vendorUserId() != null && c.vendorUserId() == l.vendorUserId()) {
                shopPresent = true;
            }
            if (inScope(c, l)) {
                matching.add(l);
                base += Math.max(0, l.amount() - (already == null ? 0 : already.getOrDefault(l.cartItemId(), 0L)));
            }
        }
        if (matching.isEmpty()) {
            boolean shopOut = !lines.isEmpty() && lines.stream().noneMatch(l -> vendorInScope(c, l));
            return new Check(c.tier() == Tier.SHOP && !shopPresent ? IneligibleReason.SHOP_MISMATCH
                    : shopOut ? IneligibleReason.SHOP_NOT_IN_SCOPE : IneligibleReason.NO_MATCHING_ITEMS, 0, List.of(), 0);
        }
        if (base < c.minOrder()) {
            return new Check(IneligibleReason.MIN_ORDER_NOT_MET, c.minOrder() - base, matching, base);
        }
        return new Check(null, 0, matching, base);
    }

    /** Số giảm trên tiền hàng {@code base} (PERCENTAGE có trần, FIXED_AMOUNT), không vượt {@code base}. */
    public static long merchandiseDiscount(Candidate c, long base) {
        if (base <= 0) {
            return 0;
        }
        long d;
        if (c.discountType() == DiscountType.PERCENTAGE) {
            d = DiscountAllocator.multiplyDivide(base, c.value(), 100);
            if (c.maxCap() != null && c.maxCap() > 0) {
                d = Math.min(d, c.maxCap());
            }
        } else if (c.discountType() == DiscountType.FIXED_AMOUNT) {
            d = c.value();
        } else {
            return 0;
        }
        return Math.max(0, Math.min(d, base));
    }

    /** Số giảm phí ship của mã FREESHIP trên phí còn lại {@code fee}. */
    public static long shippingDiscount(Candidate c, long fee) {
        if (fee <= 0) {
            return 0;
        }
        long cap = c.maxCap() == null || c.maxCap() <= 0 ? fee : c.maxCap();
        return Math.min(cap, fee);
    }
}
