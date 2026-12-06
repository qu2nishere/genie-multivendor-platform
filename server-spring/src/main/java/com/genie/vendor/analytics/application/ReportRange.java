// Khoảng thời gian của báo cáo shop — giờ Việt Nam (UC-VND-08 b2; API_SPEC 10.2, 10.9; plan C10 N2, D6, Q03.01)
package com.genie.vendor.analytics.application;

import com.genie.common.error.InvalidRequestException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

/**
 * Kỳ báo cáo gồm các ngày {@code from … to} (bao gồm, giờ VN) — mốc tính trong SQL là {@code [start, end)}.
 * {@link #previous()} = kỳ liền trước cùng số ngày. Preset: {@code today}, {@code 7d}, {@code 30d} (gồm hôm nay);
 * {@code custom}: {@code from ≤ to ≤ hôm nay}, ≤ {@value #MAX_DAYS} ngày — sai → {@code 422 GNE-VAL-4220}.
 */
public record ReportRange(String key, LocalDate from, LocalDate to, String comparisonLabel) {

    public static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    static final int MAX_DAYS = 365;

    /** Bộ chọn của màn Phân tích (10.9). */
    public static ReportRange parse(String range, String from, String to, LocalDate today) {
        String r = range == null || range.isBlank() ? "7d" : range;
        return switch (r) {
            case "today" -> new ReportRange(r, today, today, "PREVIOUS_DAY");
            case "7d" -> lastDays(r, 7, today, "PREVIOUS_7_DAYS");
            case "30d" -> lastDays(r, 30, today, "PREVIOUS_30_DAYS");
            case "custom" -> custom(from, to, today);
            default -> throw InvalidRequestException.of("range", "ONE_OF", range, "range ∈ today, 7d, 30d, custom.");
        };
    }

    /** {@code n} ngày gần nhất, gồm hôm nay. */
    public static ReportRange lastDays(String key, int n, LocalDate today, String label) {
        return new ReportRange(key, today.minusDays(n - 1L), today, label);
    }

    private static ReportRange custom(String from, String to, LocalDate today) {
        LocalDate f = date("from", from);
        LocalDate t = date("to", to);
        if (f.isAfter(t) || t.isAfter(today)) {
            throw InvalidRequestException.of("to", "OUT_OF_RANGE", to, "Cần from ≤ to ≤ hôm nay.");
        }
        if (ChronoUnit.DAYS.between(f, t) + 1 > MAX_DAYS) {
            throw InvalidRequestException.of("to", "OUT_OF_RANGE", to, "Tối đa 365 ngày.");
        }
        return new ReportRange("custom", f, t, "PREVIOUS_PERIOD");
    }

    private static LocalDate date(String field, String value) {
        if (value == null || value.isBlank()) {
            throw InvalidRequestException.of(field, "REQUIRED", value, field + " bắt buộc khi range = custom.");
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw InvalidRequestException.of(field, "INVALID_FORMAT", value, field + " dạng YYYY-MM-DD.");
        }
    }

    public long days() {
        return ChronoUnit.DAYS.between(from, to) + 1;
    }

    /** 00:00 giờ VN của ngày đầu. */
    public OffsetDateTime start() {
        return from.atStartOfDay(VN).toOffsetDateTime();
    }

    /** 00:00 giờ VN của ngày sau ngày cuối (loại trừ). */
    public OffsetDateTime end() {
        return to.plusDays(1).atStartOfDay(VN).toOffsetDateTime();
    }

    public ReportRange previous() {
        long n = days();
        return new ReportRange(key, from.minusDays(n), from.minusDays(1), comparisonLabel);
    }

    /** Hôm nay theo giờ VN. */
    public static LocalDate today(java.time.Clock clock) {
        return LocalDate.ofInstant(clock.instant(), VN);
    }
}
