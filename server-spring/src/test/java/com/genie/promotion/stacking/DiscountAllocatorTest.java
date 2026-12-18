package com.genie.promotion.stacking;

import static org.assertj.core.api.Assertions.assertThat;

import com.genie.promotion.stacking.application.DiscountAllocator;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Phân bổ theo tỷ lệ (plan C6 D3, N5): tổng đúng bằng số giảm, không phần nào âm / vượt trọng số. */
class DiscountAllocatorTest {

    @ParameterizedTest
    @CsvSource({
            "50000, 100000",
            "10001, 33333;33333;33334",
            "7, 1;1;1;1;1;1;1",
            "99999, 12345;67890;11111;2222;9;1;77",
            "1, 100;200",
            "0, 100;200"
    })
    void sumEqualsTotalAndNeverExceedsWeight(long total, String weightsCsv) {
        long[] weights = Arrays.stream(weightsCsv.split(";")).mapToLong(Long::parseLong).toArray();
        long[] out = DiscountAllocator.allocate(total, weights);
        assertThat(Arrays.stream(out).sum()).isEqualTo(Math.min(total, Arrays.stream(weights).sum()));
        for (int k = 0; k < out.length; k++) {
            assertThat(out[k]).isBetween(0L, weights[k]);
        }
    }

    @Test
    void remainderGoesToLargestLine() {
        long[] out = DiscountAllocator.allocate(100, new long[] {1, 1, 1});
        assertThat(Arrays.stream(out).sum()).isEqualTo(3);   // bị cắt về tổng trọng số
        long[] odd = DiscountAllocator.allocate(10, new long[] {30, 30, 40});
        assertThat(odd).containsExactly(3, 3, 4);
        long[] rem = DiscountAllocator.allocate(10, new long[] {1, 1, 98});
        assertThat(rem[2]).isGreaterThanOrEqualTo(9);
        assertThat(Arrays.stream(rem).sum()).isEqualTo(10);
    }

    @Test
    void zeroWeightsGetNothing() {
        assertThat(DiscountAllocator.allocate(500, new long[] {0, 0})).containsExactly(0, 0);
        assertThat(DiscountAllocator.allocate(500, new long[] {})).isEmpty();
    }
}
