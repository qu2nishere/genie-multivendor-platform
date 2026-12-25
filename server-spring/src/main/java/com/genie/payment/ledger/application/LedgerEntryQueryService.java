// Tra cứu + xuất sổ cái tài chính cho nhân viên — UC-PAY-06 / UC-ADM-06 (API_SPEC 11.9; plan C10 D8, Q04.02)
package com.genie.payment.ledger.application;

import com.genie.common.api.CursorPage;
import com.genie.common.csv.SafeCsv;
import com.genie.common.error.InvalidRequestException;
import com.genie.payment.ledger.domain.FinancialEventType;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Chỉ đọc {@code financial_ledger} (sổ cái thuộc C3, chỉ ghi thêm qua {@link LedgerPoster}). Keyset theo {@code seq} giảm
 * dần: dòng mới ghi giữa hai trang có {@code seq} lớn hơn con trỏ nên không làm trùng / sót.
 */
@Service
@Transactional(readOnly = true)
public class LedgerEntryQueryService {

    public static final int DEFAULT_LIMIT = 50;
    public static final int MAX_LIMIT = 100;
    public static final int EXPORT_MAX = 100_000;
    static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    private final NamedParameterJdbcTemplate jdbc;

    public LedgerEntryQueryService(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Một dòng sổ cái (11.9): {@code debit} / {@code credit} = {@code null} khi bằng 0. */
    public record LedgerEntryView(long seq, OffsetDateTime createdAt, String eventType, String reference, String account,
                                  Long debit, Long credit) {
    }

    /** Bộ lọc đã chuẩn hóa. */
    public record Filter(String eventType, String q, OffsetDateTime from, OffsetDateTime to, String account) {

        public Filter(String eventType, String q, OffsetDateTime from, OffsetDateTime to) {
            this(eventType, q, from, to, null);
        }
    }

    public record Result(CursorPage<LedgerEntryView> page, long debitTotal, long creditTotal) {
    }

    public Filter filter(String eventType, String q, String from, String to) {
        return filter(eventType, q, from, to, null);
    }

    /** Như trên, lọc thêm đúng một tài khoản (plan sửa sổ cái L06.07). */
    public Filter filter(String eventType, String q, String from, String to, String account) {
        String acc = account == null || account.isBlank() ? null : account.trim();
        if (acc != null) {
            try {
                com.genie.payment.ledger.domain.LedgerAccount.valueOf(acc);
            } catch (IllegalArgumentException e) {
                throw InvalidRequestException.of("account", "ONE_OF", account, "Tài khoản sổ cái không hợp lệ.");
            }
        }
        String type = eventType == null || eventType.isBlank() ? null : eventType.trim();
        if (type != null) {
            try {
                FinancialEventType.valueOf(type);
            } catch (IllegalArgumentException e) {
                throw InvalidRequestException.of("event_type", "ONE_OF", eventType, "Loại sự kiện sổ cái không hợp lệ.");
            }
        }
        String needle = q == null ? null : q.trim();
        if (needle != null && needle.length() > 100) {
            throw InvalidRequestException.of("q", "TOO_LONG", q, "Từ khóa tối đa 100 ký tự.");
        }
        LocalDate f = date("from", from);
        LocalDate t = date("to", to);
        if (f != null && t != null && f.isAfter(t)) {
            throw InvalidRequestException.of("from", "AFTER_TO", from, "from phải ≤ to.");
        }
        return new Filter(type, needle == null || needle.isEmpty() ? null : needle,
                f == null ? null : f.atStartOfDay(VN).toOffsetDateTime(),
                t == null ? null : t.plusDays(1).atStartOfDay(VN).toOffsetDateTime(), acc);
    }

    public Result search(Filter f, String cursor, Integer limit) {
        int lim = limit == null ? DEFAULT_LIMIT : limit;
        if (lim < 1 || lim > MAX_LIMIT) {
            throw InvalidRequestException.of("limit", "OUT_OF_RANGE", limit, "limit 1–100.");
        }
        MapSqlParameterSource p = params(f);
        String where = where(f);
        if (cursor != null && !cursor.isBlank()) {
            p.addValue("after", decode(cursor));
            where += " AND seq < :after";
        }
        List<LedgerEntryView> rows = jdbc.query(SELECT + where + " ORDER BY seq DESC LIMIT :lim",
                p.addValue("lim", lim + 1), (rs, n) -> view(rs));
        boolean more = rows.size() > lim;
        List<LedgerEntryView> items = more ? rows.subList(0, lim) : rows;
        String next = more ? encode(items.get(items.size() - 1).seq()) : null;
        long[] totals = jdbc.queryForObject(
                "SELECT coalesce(sum(debit), 0) AS d, coalesce(sum(credit), 0) AS c FROM financial_ledger" + where(f),
                params(f), (rs, n) -> new long[] {money(rs.getBigDecimal("d")), money(rs.getBigDecimal("c"))});
        return new Result(new CursorPage<>(List.copyOf(items), new CursorPage.Pagination(lim, more, next)), totals[0],
                totals[1]);
    }

    public long count(Filter f) {
        return jdbc.queryForObject("SELECT count(*) FROM financial_ledger" + where(f), params(f), Long.class);
    }

    /** CSV mới nhất trước, tối đa {@code max} dòng, ghi dần từng dòng. */
    public void exportCsv(Filter f, int max, Writer writer) throws IOException {
        SafeCsv csv = new SafeCsv(writer).bom();
        csv.row("Số thứ tự", "Thời gian", "Sự kiện", "Tham chiếu", "Tài khoản", "Nợ", "Có");
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        jdbc.query(SELECT + where(f) + " ORDER BY seq DESC LIMIT :lim", params(f).addValue("lim", max), rs -> {
            LedgerEntryView v = view(rs);
            try {
                csv.row(v.seq(), v.createdAt().atZoneSameInstant(VN).format(fmt), v.eventType(), v.reference(), v.account(),
                        v.debit(), v.credit());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        csv.flush();
    }

    // ---------- SQL ----------

    private static final String SELECT =
            "SELECT seq, created_at, event_type, reference_id, account, debit, credit FROM financial_ledger";

    private static String where(Filter f) {
        StringBuilder w = new StringBuilder(" WHERE TRUE");
        if (f.eventType() != null) {
            w.append(" AND event_type = :type");
        }
        if (f.q() != null) {
            w.append(" AND (reference_id ILIKE :q ESCAPE '\\' OR account ILIKE :q ESCAPE '\\')");
        }
        if (f.account() != null) {
            w.append(" AND account = :account");
        }
        if (f.from() != null) {
            w.append(" AND created_at >= :from");
        }
        if (f.to() != null) {
            w.append(" AND created_at < :to");
        }
        return w.toString();
    }

    private static MapSqlParameterSource params(Filter f) {
        MapSqlParameterSource p = new MapSqlParameterSource().addValue("type", f.eventType()).addValue("account", f.account());
        if (f.q() != null) {
            p.addValue("q", "%" + f.q().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%");
        }
        if (f.from() != null) {
            p.addValue("from", Timestamp.from(f.from().toInstant()));
        }
        if (f.to() != null) {
            p.addValue("to", Timestamp.from(f.to().toInstant()));
        }
        return p;
    }

    private static LedgerEntryView view(java.sql.ResultSet rs) throws java.sql.SQLException {
        long d = money(rs.getBigDecimal("debit"));
        long c = money(rs.getBigDecimal("credit"));
        return new LedgerEntryView(rs.getLong("seq"), rs.getObject("created_at", OffsetDateTime.class),
                rs.getString("event_type"), rs.getString("reference_id"), rs.getString("account"), d == 0 ? null : d,
                c == 0 ? null : c);
    }

    private static LocalDate date(String field, String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw InvalidRequestException.of(field, "INVALID_FORMAT", value, "Ngày dạng YYYY-MM-DD.");
        }
    }

    static String encode(long seq) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(("s" + seq).getBytes(StandardCharsets.UTF_8));
    }

    static long decode(String cursor) {
        try {
            String raw = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            if (!raw.startsWith("s")) {
                throw new IllegalArgumentException();
            }
            return Long.parseLong(raw.substring(1));
        } catch (RuntimeException e) {
            throw InvalidRequestException.of("cursor", "INVALID_FORMAT", cursor, "Con trỏ phân trang không hợp lệ.");
        }
    }

    private static long money(BigDecimal x) {
        return x == null ? 0 : x.setScale(0, RoundingMode.HALF_UP).longValue();
    }
}
