package com.genie.promotion.voucher.application;

import com.genie.auth.profile.application.AccountCounterContributor;
import java.util.Map;
import org.springframework.stereotype.Component;

/** {@code GET /me} → {@code counters.available_vouchers}: cùng số với tab "Tất cả" của Kho Voucher. */
@Component
class AvailableVoucherCounter implements AccountCounterContributor {

    private final VoucherWalletService wallet;

    AvailableVoucherCounter(VoucherWalletService wallet) {
        this.wallet = wallet;
    }

    @Override
    public Map<String, Long> countersOf(long userId) {
        return Map.of("available_vouchers", wallet.availableCount(userId));
    }
}
