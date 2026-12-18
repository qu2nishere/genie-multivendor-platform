package com.genie.support.refund.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.genie.common.error.BusinessException;
import com.genie.order.order.application.OrderRefundFacade;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Công thức tiền hoàn (plan C8 D3, N2; TS 14 hoàn nhiều lần không lệch làm tròn). */
class RefundAmountsTest {

    /**
     * Đơn 2 dòng: A 3 món × 100.000 (voucher shop 30.000, voucher sàn 10.000, Điểm 1.000), B 1 món 50.000 (không giảm);
     * ship 30.000, freeship 10.000 → khách trả 300 − 30 − 10 − 1 + 50 + 30 − 10 = 329.000.
     */
    static OrderRefundFacade.Snapshot order(long refunded) {
        var a = new OrderRefundFacade.Item(1, 11, "Tai nghe", "A", 3, 300_000, 30_000, 10_000, 1_000, 270_000, 13_500);
        var b = new OrderRefundFacade.Item(2, 12, "Ốp lưng", "B", 1, 50_000, 0, 0, 0, 50_000, 2_500);
        return new OrderRefundFacade.Snapshot(9, "TR-1", 5, 6, "DELIVERED", "VNPAY", 7L, null, 329_000, refunded,
                30_000, 10_000, List.of(a, b));
    }

    @Test
    void partialLineSplitsMoneyProportionally() {
        var r = RefundAmounts.compute(order(0), List.of(new RefundAmounts.Request(1, 1)), Map.of());
        assertThat(r.gross()).isEqualTo(90_000);
        assertThat(r.commission()).isEqualTo(4_500);
        assertThat(r.platform()).isEqualTo(3_333);
        assertThat(r.coin()).isEqualTo(333);
        assertThat(r.shipping()).isZero();
        assertThat(r.cash()).isEqualTo(90_000 - 3_333 - 333);
        assertThat(r.wholeOrder()).isFalse();
    }

    @Test
    void refundingTheRestLaterAddsUpExactlyAndIncludesShipping() {
        var first = RefundAmounts.compute(order(0), List.of(new RefundAmounts.Request(1, 1)), Map.of());
        var second = RefundAmounts.compute(order(first.cash()),
                List.of(new RefundAmounts.Request(1, 2), new RefundAmounts.Request(2, 1)), Map.of(1L, 1));
        assertThat(first.gross() + second.gross()).isEqualTo(270_000 + 50_000);
        assertThat(first.platform() + second.platform()).isEqualTo(10_000);
        assertThat(first.coin() + second.coin()).isEqualTo(1_000);
        assertThat(first.commission() + second.commission()).isEqualTo(16_000);
        assertThat(second.wholeOrder()).isTrue();
        assertThat(second.shipping()).isEqualTo(20_000);
        assertThat(first.cash() + second.cash()).isEqualTo(329_000);   // khách nhận lại đúng số đã trả
    }

    @Test
    void quantityBeyondWhatIsLeftIsRejected() {
        assertThatThrownBy(() -> RefundAmounts.compute(order(0), List.of(new RefundAmounts.Request(1, 3)), Map.of(1L, 1)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("còn 2");
        assertThatThrownBy(() -> RefundAmounts.compute(order(0), List.of(new RefundAmounts.Request(99, 1)), Map.of()))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> RefundAmounts.compute(order(0), List.of(new RefundAmounts.Request(1, 0)), Map.of()))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> RefundAmounts.compute(order(0), List.of(), Map.of()))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void cannotRefundMoreThanTheCustomerStillHasInTheOrder() {
        assertThatThrownBy(() -> RefundAmounts.compute(order(320_000),
                List.of(new RefundAmounts.Request(1, 3), new RefundAmounts.Request(2, 1)), Map.of()))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void sameLineListedTwiceIsMerged() {
        var r = RefundAmounts.compute(order(0), List.of(new RefundAmounts.Request(1, 1), new RefundAmounts.Request(1, 1)),
                Map.of());
        assertThat(r.lines()).hasSize(1);
        assertThat(r.lines().getFirst().quantity()).isEqualTo(2);
        assertThat(r.gross()).isEqualTo(180_000);
    }

    @Test
    void shareNeverDriftsAcrossManySmallRefunds() {
        long total = 0;
        for (int c = 0; c < 7; c++) {
            total += RefundAmounts.share(100_001, c, 1, 7);
        }
        assertThat(total).isEqualTo(100_001);
    }
}
