// Tiêu đề voucher shop tự sinh từ điều kiện (plan 2026-11-26 voucher D6; API_SPEC 10.7)
package com.genie.promotion.voucher.application;

import com.genie.promotion.voucher.domain.DiscountType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Hàm thuần: "Giảm 15% tối đa 50.000₫ đơn từ 200.000₫", "Giảm 30.000₫ đơn từ 399.000₫", "Freeship tối đa 30.000₫". */
public final class VoucherTitles {

    private VoucherTitles() {
    }

    public static String of(DiscountType type, BigDecimal value, BigDecimal maxDiscount, BigDecimal minOrder) {
        StringBuilder sb = new StringBuilder();
        switch (type) {
            case PERCENTAGE -> {
                sb.append("Giảm ").append(number(value)).append('%');
                if (maxDiscount != null) sb.append(" tối đa ").append(vnd(maxDiscount));
            }
            case FIXED_AMOUNT -> sb.append("Giảm ").append(vnd(value));
            case FREESHIP -> {
                sb.append("Freeship");
                if (maxDiscount != null && maxDiscount.signum() > 0) sb.append(" tối đa ").append(vnd(maxDiscount));
            }
        }
        if (minOrder != null && minOrder.signum() > 0) sb.append(" đơn từ ").append(vnd(minOrder));
        return sb.toString();
    }

    /** Số lớn trên vé: "-15%", "-50k", "-1,5tr", "Freeship" — cùng quy tắc với {@code amountLabelOf} ở web. */
    public static String amountLabel(DiscountType type, Number value, Long maxDiscount) {
        return switch (type) {
            case PERCENTAGE -> "-" + number(new BigDecimal(String.valueOf(value))) + "%";
            case FIXED_AMOUNT -> "-" + shortMoney(value.longValue());
            case FREESHIP -> maxDiscount == null || maxDiscount == 0 ? "Freeship" : "-" + shortMoney(maxDiscount);
        };
    }

    /** 30000 → "30k", 1500000 → "1,5tr". */
    private static String shortMoney(long n) {
        if (n < 1000) return n + "₫";
        boolean millions = n >= 1_000_000;
        BigDecimal unit = BigDecimal.valueOf(millions ? 1_000_000 : 1000);
        return number(BigDecimal.valueOf(n).divide(unit, 1, RoundingMode.HALF_UP)) + (millions ? "tr" : "k");
    }

    public static String vnd(long amount) {
        return vnd(BigDecimal.valueOf(amount));
    }

    /** 50000 → "50.000₫". */
    static String vnd(BigDecimal amount) {
        DecimalFormat f = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.forLanguageTag("vi-VN")));
        return f.format(amount) + "₫";
    }

    /** 15 → "15", 7.5 → "7,5". */
    static String number(BigDecimal n) {
        return n.stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
