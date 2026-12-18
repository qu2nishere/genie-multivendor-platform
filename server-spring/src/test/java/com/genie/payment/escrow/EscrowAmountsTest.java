package com.genie.payment.escrow;

import static org.assertj.core.api.Assertions.assertThat;

import com.genie.order.checkout.application.OrderMoney;
import com.genie.payment.escrow.application.EscrowAmounts;
import org.junit.jupiter.api.Test;

/** UC-PAY-05 — công thức ký quỹ đọc số đã chụp ở dòng đơn (plan C3 D12, E04.05). */
class EscrowAmountsTest {

    private static OrderMoney money(long grand, long sub, long ship, long shopDisc, long platDisc, long freeship,
                                    long coin, long gross, long commission, long subsidy) {
        return new OrderMoney(1, "TR-20260608-000001", 9, 5, 7, "VNPAY", grand, sub, ship, shopDisc, platDisc, freeship,
                coin, gross, commission, subsidy);
    }

    @Test
    void mixedCategoryCommissionIsSummedPerLineNotRecomputed() {
        // điện tử 3.5% trên 600.000 + thời trang 8% trên 400.000 = 21.000 + 32.000 (C2 đã chụp từng dòng)
        EscrowAmounts a = EscrowAmounts.of(money(1_030_000, 1_000_000, 30_000, 0, 0, 0, 0, 1_000_000, 53_000, 0));
        assertThat(a.commission()).isEqualTo(53_000);
        assertThat(a.net()).isEqualTo(947_000);
        assertThat(a.balances()).isTrue();
        assertThat(a.fundedGross()).isEqualTo(1_000_000);
    }

    @Test
    void platformFundedDiscountsDoNotReduceWhatTheShopReceives() {
        // voucher sàn 50.000 + Điểm 20.000 + freeship 30.000 → khách trả 930.000; shop vẫn nhận theo 1.000.000
        EscrowAmounts a = EscrowAmounts.of(money(930_000, 1_000_000, 30_000, 0, 50_000, 30_000, 20_000, 1_000_000,
                50_000, 0));
        assertThat(a.net()).isEqualTo(950_000);
        assertThat(a.platformBorne()).isEqualTo(100_000);
        assertThat(a.balances()).isTrue();
        assertThat(a.fundedGross()).isEqualTo(a.gross());
    }

    @Test
    void shopFreeshipIsChargedToTheShop() {
        // shop freeship: khách trả ship 0, phí hãng 30.000 do shop chịu
        EscrowAmounts a = EscrowAmounts.of(money(500_000, 500_000, 0, 0, 0, 0, 0, 500_000, 25_000, 30_000));
        assertThat(a.shopShippingSubsidy()).isEqualTo(30_000);
        assertThat(a.net()).isEqualTo(445_000);
        assertThat(a.commission() + a.shopShippingSubsidy() + a.net()).isEqualTo(a.gross());
    }

    @Test
    void subsidyNeverMakesNetNegative() {
        EscrowAmounts a = EscrowAmounts.of(money(10_000, 10_000, 0, 0, 0, 0, 0, 10_000, 500, 30_000));
        assertThat(a.net()).isZero();
        assertThat(a.shopShippingSubsidy()).isEqualTo(9_500);
    }

    @Test
    void inconsistentNumbersAreDetected() {
        assertThat(EscrowAmounts.of(money(1_000, 1_000, 30_000, 0, 0, 0, 0, 1_000, 50, 0)).balances()).isFalse();
    }
}
