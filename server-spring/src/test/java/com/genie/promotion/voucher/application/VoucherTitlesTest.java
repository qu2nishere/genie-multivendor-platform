package com.genie.promotion.voucher.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.genie.promotion.voucher.domain.DiscountType;
import org.junit.jupiter.api.Test;

class VoucherTitlesTest {

    /** Cùng kết quả với {@code amountLabelOf} ở web (voucher.api-mapper.ts). */
    @Test
    void amountLabelMatchesTheWebTicket() {
        assertThat(VoucherTitles.amountLabel(DiscountType.PERCENTAGE, 12L, 50_000L)).isEqualTo("-12%");
        assertThat(VoucherTitles.amountLabel(DiscountType.PERCENTAGE, 7.5, null)).isEqualTo("-7,5%");
        assertThat(VoucherTitles.amountLabel(DiscountType.FIXED_AMOUNT, 500L, null)).isEqualTo("-500₫");
        assertThat(VoucherTitles.amountLabel(DiscountType.FIXED_AMOUNT, 100_000L, null)).isEqualTo("-100k");
        assertThat(VoucherTitles.amountLabel(DiscountType.FIXED_AMOUNT, 1_500_000L, null)).isEqualTo("-1,5tr");
        assertThat(VoucherTitles.amountLabel(DiscountType.FREESHIP, null, 30_000L)).isEqualTo("-30k");
        assertThat(VoucherTitles.amountLabel(DiscountType.FREESHIP, null, null)).isEqualTo("Freeship");
    }
}
