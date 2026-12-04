package com.genie.promotion.stacking.application;

/**
 * Phân bổ một khoản giảm xuống các phần theo tỷ lệ trọng số (plan C6 D3, N5): mỗi phần làm tròn XUỐNG, phần dư cộng lần
 * lượt 1₫ vào phần có trọng số lớn nhất còn chỗ — tổng phân bổ ĐÚNG BẰNG số giảm, không phần nào vượt trọng số của nó,
 * không âm. Hàm thuần.
 */
public final class DiscountAllocator {

    private DiscountAllocator() {
    }

    /**
     * @param total   số cần chia (bị cắt về {@code Σ weights} nếu lớn hơn; ≤ 0 → toàn 0)
     * @param weights trọng số ≥ 0 (thường là tiền dòng còn lại)
     */
    public static long[] allocate(long total, long[] weights) {
        long[] out = new long[weights.length];
        long sum = 0;
        for (long w : weights) {
            sum += Math.max(0, w);
        }
        long amount = Math.min(Math.max(0, total), sum);
        if (amount == 0 || sum == 0) {
            return out;
        }
        long given = 0;
        for (int k = 0; k < weights.length; k++) {
            long w = Math.max(0, weights[k]);
            out[k] = multiplyDivide(amount, w, sum);
            given += out[k];
        }
        long rest = amount - given;
        while (rest > 0) {
            int best = -1;
            for (int k = 0; k < weights.length; k++) {
                if (out[k] < Math.max(0, weights[k]) && (best < 0 || weights[k] > weights[best])) {
                    best = k;
                }
            }
            if (best < 0) {
                break;
            }
            long room = Math.max(0, weights[best]) - out[best];
            long add = Math.min(room, rest);
            out[best] += add;
            rest -= add;
        }
        return out;
    }

    /** {@code floor(a × b / c)} không tràn số với tiền VND thực tế. */
    static long multiplyDivide(long a, long b, long c) {
        return java.math.BigInteger.valueOf(a).multiply(java.math.BigInteger.valueOf(b))
                .divide(java.math.BigInteger.valueOf(c)).longValue();
    }
}
