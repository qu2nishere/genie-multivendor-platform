package com.genie.vendor.analytics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.genie.common.error.InvalidRequestException;
import com.genie.vendor.analytics.application.ReportRange;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/** Biên ngày theo giờ Việt Nam + kỳ so sánh (plan C10 Q03.04). */
class ReportRangeTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 3, 1);

    @Test
    void todayIsComputedInVietnamTime() {
        // 2026-02-28 17:30 UTC = 2026-03-01 00:30 giờ VN
        Clock c = Clock.fixed(Instant.parse("2026-02-28T17:30:00Z"), ZoneOffset.UTC);
        assertThat(ReportRange.today(c)).isEqualTo(LocalDate.of(2026, 3, 1));
        assertThat(ReportRange.today(Clock.fixed(Instant.parse("2026-02-28T16:59:59Z"), ZoneOffset.UTC)))
                .isEqualTo(LocalDate.of(2026, 2, 28));
    }

    @Test
    void presetsIncludeTodayAndCompareWithThePreviousPeriod() {
        ReportRange today = ReportRange.parse("today", null, null, TODAY);
        assertThat(today.start()).isEqualTo(OffsetDateTime.parse("2026-03-01T00:00+07:00"));
        assertThat(today.end()).isEqualTo(OffsetDateTime.parse("2026-03-02T00:00+07:00"));
        assertThat(today.previous().from()).isEqualTo(LocalDate.of(2026, 2, 28));
        assertThat(today.comparisonLabel()).isEqualTo("PREVIOUS_DAY");

        ReportRange week = ReportRange.parse("7d", null, null, TODAY);
        assertThat(week.from()).isEqualTo(LocalDate.of(2026, 2, 23));   // tháng 2 có 28 ngày
        assertThat(week.previous().from()).isEqualTo(LocalDate.of(2026, 2, 16));
        assertThat(week.previous().to()).isEqualTo(LocalDate.of(2026, 2, 22));

        ReportRange month = ReportRange.parse("30d", null, null, TODAY);
        assertThat(month.days()).isEqualTo(30);
        assertThat(month.from()).isEqualTo(LocalDate.of(2026, 1, 31));
        assertThat(ReportRange.parse(null, null, null, TODAY).key()).isEqualTo("7d");
    }

    @Test
    void customRangeIsValidated() {
        ReportRange r = ReportRange.parse("custom", "2026-01-01", "2026-01-31", TODAY);
        assertThat(r.days()).isEqualTo(31);
        assertThat(r.previous().from()).isEqualTo(LocalDate.of(2025, 12, 1));
        assertThat(r.comparisonLabel()).isEqualTo("PREVIOUS_PERIOD");
        assertThat(ReportRange.parse("custom", "2025-03-02", "2026-03-01", TODAY).days()).isEqualTo(365);

        assertThatThrownBy(() -> ReportRange.parse("custom", "2025-03-01", "2026-03-01", TODAY))
                .isInstanceOf(InvalidRequestException.class);   // 366 ngày
        assertThatThrownBy(() -> ReportRange.parse("custom", "2026-02-10", "2026-02-01", TODAY))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> ReportRange.parse("custom", "2026-02-10", "2026-03-02", TODAY))
                .isInstanceOf(InvalidRequestException.class);   // tới ngày mai
        assertThatThrownBy(() -> ReportRange.parse("custom", null, "2026-02-01", TODAY))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> ReportRange.parse("custom", "01/02/2026", "2026-02-01", TODAY))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> ReportRange.parse("90d", null, null, TODAY)).isInstanceOf(InvalidRequestException.class);
    }
}
