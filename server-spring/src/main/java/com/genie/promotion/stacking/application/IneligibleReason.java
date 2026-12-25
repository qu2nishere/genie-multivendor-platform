package com.genie.promotion.stacking.application;

/**
 * Lý do một voucher không áp được (API 6.9 {@code ineligible_reason}; plan C6 D4). Web dịch qua khóa
 * {@code checkout.voucher.reason.*}; server kèm câu tiếng Việt ở {@code ineligible_message} / {@code warnings[].message}.
 */
public enum IneligibleReason {
    /** Không có sản phẩm nào trong giỏ thuộc phạm vi của mã. */
    NO_MATCHING_ITEMS,
    /** Chưa đạt giá trị đơn tối thiểu ({@code missing} = số còn thiếu). */
    MIN_ORDER_NOT_MET,
    NOT_STARTED,
    EXPIRED,
    /** Shop / sàn đã tắt mã, hoặc shop của mã không còn hoạt động. */
    DISABLED,
    /** Hết tổng lượt dùng. */
    OUT_OF_QUOTA,
    /** Người mua đã dùng hết lượt của mình. */
    USER_LIMIT_REACHED,
    BUDGET_EXHAUSTED,
    /** Quà đổi Điểm chỉ dùng được khi có trong Kho Voucher. */
    NOT_IN_WALLET,
    /** Voucher shop không thuộc shop của nhóm hàng. */
    SHOP_MISMATCH,
    /** Mã freeship sàn chỉ áp cho một số shop, các shop trong đơn không thuộc phạm vi. */
    SHOP_NOT_IN_SCOPE,
    /** Mã freeship nhưng các đơn đã được miễn phí vận chuyển. */
    NO_SHIPPING_FEE,
    /** Mã freeship nhưng mọi shop hợp lệ đều đã tự miễn phí ship (policy 5.3 bước 3) — không mất lượt. */
    SHOP_ALREADY_FREESHIP,
    /** Mã đúng điều kiện nhưng không giảm thêm được (đã chạm trần 85% mỗi món hoặc Price Floor 1.000₫). */
    STACKING_LIMIT;

    /** Câu hiển thị tiếng Việt (snapshot cho client chưa dịch). */
    public String message(long missing) {
        return switch (this) {
            case NO_MATCHING_ITEMS -> "Không có sản phẩm nào trong đơn áp dụng được mã này.";
            case MIN_ORDER_NOT_MET -> "Chưa đạt giá trị tối thiểu, mua thêm " + vnd(missing) + ".";
            case NOT_STARTED -> "Mã chưa tới thời gian sử dụng.";
            case EXPIRED -> "Mã đã hết hạn.";
            case DISABLED -> "Mã đã ngừng áp dụng.";
            case OUT_OF_QUOTA -> "Mã đã hết lượt sử dụng.";
            case USER_LIMIT_REACHED -> "Bạn đã dùng hết lượt của mã này.";
            case BUDGET_EXHAUSTED -> "Mã đã hết ngân sách khuyến mãi.";
            case NOT_IN_WALLET -> "Mã quà đổi Điểm — chỉ dùng được khi có trong Kho Voucher của bạn.";
            case SHOP_MISMATCH -> "Mã không thuộc shop này.";
            case SHOP_NOT_IN_SCOPE -> "Mã không áp dụng cho shop trong đơn này.";
            case NO_SHIPPING_FEE -> "Đơn đã được miễn phí vận chuyển.";
            case SHOP_ALREADY_FREESHIP -> "Shop đã miễn phí vận chuyển cho đơn này.";
            case STACKING_LIMIT -> "Đơn đã đạt mức giảm giá tối đa.";
        };
    }

    static String vnd(long amount) {
        String digits = String.valueOf(Math.max(0, amount));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) {
                sb.append('.');
            }
            sb.append(digits.charAt(i));
        }
        return sb.append("₫").toString();
    }
}
