package com.genie.payment.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.genie.payment.ledger.application.LedgerGroup;
import com.genie.payment.ledger.domain.FinancialEventType;
import com.genie.payment.ledger.domain.LedgerAccount;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** UC-PAY-06 — nhóm bút toán luôn cân (plan C3 E03.04). */
class LedgerGroupTest {

    @Test
    void balancedGroupOfSixLinesBuilds() {
        LedgerGroup g = LedgerGroup.of("order:1").order(1L).vendor(9L)
                .debit(FinancialEventType.ESCROW_IN, LedgerAccount.GATEWAY_CLEARING, 980_000)
                .debit(FinancialEventType.PLATFORM_VOUCHER, LedgerAccount.MARKETING_EXPENSE, 50_000)
                .debit(FinancialEventType.COIN_COST, LedgerAccount.MARKETING_EXPENSE, 0)       // bỏ dòng 0
                .credit(FinancialEventType.ESCROW_IN, LedgerAccount.ESCROW_LIABILITY, 1_000_000)
                .credit(FinancialEventType.ESCROW_IN, LedgerAccount.SHIPPING_PAYABLE, 30_000)
                .build();
        assertThat(g.lines()).hasSize(4);
        assertThat(g.totalDebit()).isEqualByComparingTo("1030000");
        assertThat(g.totalCredit()).isEqualByComparingTo("1030000");
        assertThat(g.orderId()).isEqualTo(1L);
    }

    @Test
    void oneDongOffIsRejected() {
        assertThatThrownBy(() -> LedgerGroup.of("order:2")
                .debit(FinancialEventType.ESCROW_IN, LedgerAccount.BANK, 100_001)
                .credit(FinancialEventType.ESCROW_IN, LedgerAccount.ESCROW_LIABILITY, 100_000)
                .build()).isInstanceOf(IllegalStateException.class).hasMessageContaining("lệch");
    }

    @Test
    void negativeOrFractionalAmountsAreRejected() {
        assertThatThrownBy(() -> LedgerGroup.of("x").debit(FinancialEventType.REFUND, LedgerAccount.BANK, -1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> LedgerGroup.of("x")
                .debit(FinancialEventType.REFUND, LedgerAccount.BANK, new BigDecimal("1.005")))
                .isInstanceOf(ArithmeticException.class);
    }

    @Test
    void allZeroGroupIsEmptyAndReferenceIsRequired() {
        assertThat(LedgerGroup.of("x").debit(FinancialEventType.GATEWAY_FEE, LedgerAccount.GATEWAY_FEE_EXPENSE, 0)
                .credit(FinancialEventType.GATEWAY_FEE, LedgerAccount.GATEWAY_CLEARING, 0).build().isEmpty()).isTrue();
        assertThatThrownBy(() -> LedgerGroup.of(" ")).isInstanceOf(IllegalArgumentException.class);
    }
}
