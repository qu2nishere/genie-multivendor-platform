package com.genie.order.checkout.application;

import com.genie.common.domain.PaymentMethod;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Phương thức thanh toán dùng được theo tổng tiền của <b>cả phiên</b> (policy thanh toán tối thiểu mục 5.2; API 6.8, 6.10,
 * 6.12). Mức tối thiểu do {@code payment} khai qua {@link PaymentInitiator#minAmount}. Không làm tròn lên, không tự đổi
 * phương thức khách chọn.
 */
@Component
public class PaymentMethodPolicy {

    public static final String BELOW_MIN_AMOUNT = "BELOW_MIN_AMOUNT";

    private final PaymentInitiator payments;

    public PaymentMethodPolicy(PaymentInitiator payments) {
        this.payments = payments;
    }

    /**
     * Một phương thức trong {@code payment_methods} (6.8, 6.10–6.12). {@code coinReductionNeeded} = số Điểm cần dùng bớt để đạt mức; {@code null} khi không cần hoặc
     * bớt hết Điểm vẫn không đủ.
     */
    public record Option(PaymentMethod method, boolean isAvailable, String reason, Long minAmount,
                         Long coinReductionNeeded) {
    }

    public List<Option> options(long amount, long coinsApplied) {
        return Arrays.stream(PaymentMethod.values()).map(m -> {
            long min = payments.minAmount(m);
            long missing = min - amount;
            return missing <= 0 ? new Option(m, true, null, min > 0 ? min : null, null)
                    : new Option(m, false, BELOW_MIN_AMOUNT, min, coinsApplied >= missing ? missing : null);
        }).toList();
    }

    /** @throws BusinessException {@code 422 GNE-PAY-4221} — gọi TRƯỚC mọi thao tác ghi */
    public void require(PaymentMethod method, long amount) {
        long min = payments.minAmount(method);
        if (amount < min) {
            throw new BusinessException(ErrorCode.PAYMENT_AMOUNT_BELOW_MIN,
                    Map.of("method", method.name(), "amount", amount, "min_amount", min));
        }
    }
}
