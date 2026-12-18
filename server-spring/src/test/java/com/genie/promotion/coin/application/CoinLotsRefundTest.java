package com.genie.promotion.coin.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Hoàn Điểm giữ hạn lô gốc (plan C6 X05.02) — dựng lại theo FEFO các lô mà một lần trừ đã tiêu. */
class CoinLotsRefundTest {

    private static final OffsetDateTime JAN = OffsetDateTime.of(2027, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC);
    private static final OffsetDateTime MAR = JAN.plusMonths(2);
    private static final OffsetDateTime JUN = JAN.plusMonths(5);

    private static final List<CoinLots.Lot> LOTS = List.of(
            new CoinLots.Lot(1, JUN, 300), new CoinLots.Lot(2, JAN, 100), new CoinLots.Lot(3, MAR, 200));

    @Test
    void refundReturnsTheLotsTheDebitConsumed() {
        // lần trừ trước (id 4) tiêu 50 Điểm lô JAN; lần trừ checkout (id 5) tiêu 50 JAN + 200 MAR + 50 JUN
        List<CoinLots.Debit> debits = List.of(new CoinLots.Debit(4, 50, "x"), new CoinLots.Debit(5, 300, "checkout:9"));
        List<CoinLots.Slice> all = CoinLots.slicesOfDebit(LOTS, debits, "checkout:9", 0, 300);
        assertThat(all).containsExactly(new CoinLots.Slice(JAN, 50), new CoinLots.Slice(MAR, 200),
                new CoinLots.Slice(JUN, 50));
    }

    @Test
    void secondPartialRefundContinuesAfterTheFirst() {
        List<CoinLots.Debit> debits = List.of(new CoinLots.Debit(4, 50, "x"), new CoinLots.Debit(5, 300, "checkout:9"));
        List<CoinLots.Slice> first = CoinLots.slicesOfDebit(LOTS, debits, "checkout:9", 0, 120);
        assertThat(first).containsExactly(new CoinLots.Slice(JAN, 50), new CoinLots.Slice(MAR, 70));
        List<CoinLots.Slice> second = CoinLots.slicesOfDebit(LOTS, debits, "checkout:9", 120, 180);
        assertThat(second).containsExactly(new CoinLots.Slice(MAR, 130), new CoinLots.Slice(JUN, 50));
    }

    @Test
    void unknownDebitFallsBackToNewLot() {
        assertThat(CoinLots.slicesOfDebit(LOTS, List.of(), "checkout:1", 0, 40))
                .containsExactly(new CoinLots.Slice(null, 40));
    }
}
