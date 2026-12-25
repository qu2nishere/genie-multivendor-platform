// Ví & sổ giao dịch người bán — UC-VND-20 (API_SPEC 10.10, 17 mục 2; plan C9 D1, D6, D7, N6)
package com.genie.payment.wallet.application;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.genie.common.csv.SafeCsv;
import com.genie.common.error.InvalidRequestException;
import com.genie.vendor.shop.application.ShopFacade;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Chỉ đọc (N6). Read-model SQL trên {@code vendor_wallets}, {@code escrow_ledgers}, {@code wallet_transactions},
 * {@code withdrawal_requests}, {@code orders} — không nạp entity. Thời gian lọc theo giờ Việt Nam.
 * <p><b>Sổ hợp nhất</b> (API 17 mục 2) gồm ba nguồn:
 * <ol>
 *   <li>ký quỹ của shop → {@code SALE} (trạng thái {@code HELD} khi còn giữ / chờ COD / khiếu nại, {@code AVAILABLE} khi đã giải
 *       ngân, {@code REFUNDED} khi đã hoàn) — bỏ ký quỹ đóng khi chưa nhận đồng nào (đơn COD hủy trước giao);</li>
 *   <li>{@code wallet_transactions} → {@code RELEASE} (giải ngân / điều chỉnh tăng), {@code PAYOUT} (rút xong), {@code REFUND}
 *       (thu hồi / điều chỉnh giảm), {@code RETURN_SHIPPING} (phí ship trả hàng, trừ nợ — V40);</li>
 *   <li>lệnh rút còn mở → {@code PAYOUT} trạng thái {@code PAYOUT_PENDING} (tiền đang giữ, số dư chưa đổi — D2).</li>
 * </ol>
 */
@Service
@Transactional(readOnly = true)
public class SellerWalletQuery {

    public static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    public static final Set<String> TYPES = Set.of("SALE", "RELEASE", "PAYOUT", "REFUND", "RETURN_SHIPPING");
    public static final int MAX_SIZE = 100;
    public static final int EXPORT_MAX = 10_000;
    static final DateTimeFormatter CSV_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final NamedParameterJdbcTemplate jdbc;
    private final ShopFacade shops;
    private final Clock clock;
    private final long minWithdrawal;

    public SellerWalletQuery(NamedParameterJdbcTemplate jdbc, ShopFacade shops, Clock clock,
                             @Value("${genie.wallet.min-withdrawal:100000}") long minWithdrawal) {
        this.jdbc = jdbc;
        this.shops = shops;
        this.clock = clock;
        this.minWithdrawal = minWithdrawal;
    }

    // ---------- Tổng quan (D1 — khuôn API 10.10) ----------

    public record Revenue(long value, long previous) {
    }

    public record CommissionExample(long gross, BigDecimal commissionRate, long commission, long shipping, long net) {
    }

    public record PayoutAccountView(String bankName, String accountHolder, String accountNumberMasked, boolean isVerified) {
    }

    public record WalletOverview(long availableBalance, long heldBalance, long codPending, long pendingWithdrawal,
                                 @JsonProperty("revenue_30d") Revenue revenue30d, CommissionExample commissionExample,
                                 PayoutAccountView payoutAccount, long minWithdrawal, long outstandingDebt) {
    }

    public WalletOverview overview(long vendorUserId) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        MapSqlParameterSource p = new MapSqlParameterSource("v", vendorUserId)
                .addValue("now", ts(now))
                .addValue("d30", ts(now.minusDays(30)))
                .addValue("d60", ts(now.minusDays(60)));
        long[] wallet = jdbc.query("SELECT balance, pending_withdrawal FROM vendor_wallets WHERE vendor_id = :v", p,
                rs -> rs.next() ? new long[] {money(rs.getBigDecimal(1)), money(rs.getBigDecimal(2))} : new long[] {0, 0});
        long[] escrow = jdbc.queryForObject("""
                SELECT coalesce(sum(net_amount) FILTER (WHERE status IN ('HELD', 'FROZEN', 'DISPUTED')), 0) AS held,
                       coalesce(sum(net_amount) FILTER (WHERE status = 'PENDING_FUNDING'), 0) AS cod,
                       coalesce(sum(gross_amount) FILTER (WHERE status <> 'REFUNDED'
                           AND created_at >= :d30 AND created_at < :now), 0) AS rev,
                       coalesce(sum(gross_amount) FILTER (WHERE status <> 'REFUNDED'
                           AND created_at >= :d60 AND created_at < :d30), 0) AS prev
                FROM escrow_ledgers WHERE vendor_id = :v""", p, (rs, n) -> new long[] {
                money(rs.getBigDecimal("held")), money(rs.getBigDecimal("cod")), money(rs.getBigDecimal("rev")),
                money(rs.getBigDecimal("prev"))});
        CommissionExample example = jdbc.query("""
                SELECT gross_amount, commission_fee, net_amount, shop_shipping_subsidy + return_shipping_charge AS shipping
                FROM escrow_ledgers
                WHERE vendor_id = :v AND gross_amount > 0 AND status <> 'REFUNDED'
                ORDER BY created_at DESC, id DESC LIMIT 1""", p, rs -> {
            if (!rs.next()) {
                return new CommissionExample(0, defaultRatePercent(), 0, 0, 0);
            }
            BigDecimal gross = rs.getBigDecimal(1);
            BigDecimal commission = rs.getBigDecimal(2);
            BigDecimal rate = commission.multiply(BigDecimal.valueOf(100)).divide(gross, 1, RoundingMode.HALF_UP);
            return new CommissionExample(money(gross), rate, money(commission), money(rs.getBigDecimal(4)),
                    money(rs.getBigDecimal(3)));
        });
        BigDecimal debt = jdbc.queryForObject("SELECT coalesce(sum(remaining), 0) FROM vendor_debts WHERE vendor_id = :v "
                + "AND status = 'OPEN'", p, BigDecimal.class);
        PayoutAccountView account = shops.payoutAccount(vendorUserId)
                .map(a -> new PayoutAccountView(a.bankName(), a.accountHolder(), maskAccount(a.accountNumber()), a.verified()))
                .orElse(null);
        return new WalletOverview(wallet[0] - wallet[1], escrow[0], escrow[1], wallet[1], new Revenue(escrow[2], escrow[3]),
                example, account, minWithdrawal, money(debt));
    }

    /** Ví dụ "Cách tính tiền về ví" khi shop chưa bán đơn nào: hoa hồng mặc định của sàn ({@code platform_settings}). */
    private BigDecimal defaultRatePercent() {
        List<BigDecimal> v = jdbc.query("SELECT (value_json #>> '{}')::numeric FROM platform_settings "
                + "WHERE setting_key = 'commission.default_rate'", Map.of(), (rs, n) -> rs.getBigDecimal(1));
        BigDecimal fraction = v.isEmpty() || v.get(0) == null ? new BigDecimal("0.05") : v.get(0);
        return fraction.multiply(BigDecimal.valueOf(100)).setScale(1, RoundingMode.HALF_UP);
    }

    // ---------- Sổ giao dịch (D6) ----------

    /** Bộ lọc đã chuẩn hóa: tháng (giờ VN), loại, từ khóa mã tham chiếu. */
    public record Filter(YearMonth month, String type, String q) {
    }

    public record StatementRow(long id, OffsetDateTime createdAt, String referenceCode, String type, String description,
                               long grossAmount, long commissionAmount, long netAmount, String state) {
    }

    public record Statement(List<StatementRow> items, long totalItems, long totalIn, long totalOut,
                            List<String> availableMonths) {
    }

    public Filter filter(String month, String type, String q) {
        YearMonth m;
        if (month == null || month.isBlank()) {
            m = YearMonth.from(clock.instant().atZone(VN));   // MutableClock.withZone bỏ qua múi giờ (CLAUDE.md mục 9)
        } else {
            try {
                m = YearMonth.parse(month.trim());
            } catch (DateTimeParseException e) {
                throw InvalidRequestException.of("month", "INVALID_FORMAT", month, "Tháng dạng YYYY-MM.");
            }
        }
        String t = type == null || type.isBlank() ? null : type.trim().toUpperCase();
        if (t != null && !TYPES.contains(t)) {
            throw InvalidRequestException.of("type", "ONE_OF", type, "Loại giao dịch: SALE, RELEASE, PAYOUT, REFUND, RETURN_SHIPPING.");
        }
        String needle = q == null || q.isBlank() ? null : q.trim();
        if (needle != null && needle.length() > 50) {
            throw InvalidRequestException.of("q", "TOO_LONG", q, "Từ khóa tối đa 50 ký tự.");
        }
        return new Filter(m, t, needle);
    }

    public Statement statement(long vendorUserId, Filter f, int page, int size) {
        if (page < 1) {
            throw InvalidRequestException.of("page", "OUT_OF_RANGE", page, "page ≥ 1.");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw InvalidRequestException.of("size", "OUT_OF_RANGE", size, "size 1–100.");
        }
        MapSqlParameterSource p = params(vendorUserId, f);
        String where = where(f);
        List<StatementRow> items = jdbc.query(ROWS + "SELECT * FROM rows" + where
                        + " ORDER BY created_at DESC, id DESC LIMIT :lim OFFSET :off",
                p.addValue("lim", size).addValue("off", (long) (page - 1) * size), (rs, n) -> row(rs));
        long[] totals = jdbc.queryForObject(ROWS + "SELECT count(*) AS c, "
                + "coalesce(sum(net_amount) FILTER (WHERE net_amount > 0), 0) AS i, "
                + "coalesce(sum(net_amount) FILTER (WHERE net_amount < 0), 0) AS o FROM rows" + where, p,
                (rs, n) -> new long[] {rs.getLong("c"), money(rs.getBigDecimal("i")), money(rs.getBigDecimal("o"))});
        List<String> months = new ArrayList<>(jdbc.queryForList(ROWS + """
                SELECT DISTINCT to_char(created_at AT TIME ZONE 'Asia/Ho_Chi_Minh', 'YYYY-MM') AS m FROM rows
                ORDER BY m DESC LIMIT 24""", p, String.class));
        String current = f.month().toString();
        if (!months.contains(current)) {
            months.add(current);
            months.sort((a, b) -> b.compareTo(a));
        }
        return new Statement(items, totals[0], totals[1], totals[2], months);
    }

    /** CSV (D7): BOM UTF-8, cột Thời gian / Mã tham chiếu / Loại / Diễn giải / Gross / Hoa hồng / Net — cùng bộ lọc. */
    public void exportCsv(long vendorUserId, Filter f, Writer writer) throws IOException {
        SafeCsv csv = new SafeCsv(writer).bom();
        csv.row("Thời gian", "Mã tham chiếu", "Loại", "Diễn giải", "Doanh thu", "Phí hoa hồng", "Shop thực nhận");
        jdbc.query(ROWS + "SELECT * FROM rows" + where(f) + " ORDER BY created_at DESC, id DESC LIMIT :lim",
                params(vendorUserId, f).addValue("lim", EXPORT_MAX), rs -> {
                    StatementRow r = row(rs);
                    try {
                        csv.row(r.createdAt().atZoneSameInstant(VN).format(CSV_TIME), r.referenceCode(), typeLabel(r.type()),
                                r.description(), r.grossAmount(), r.commissionAmount(), r.netAmount());
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                });
        csv.flush();
    }

    /** Tên tệp theo API 10.10: {@code so-giao-dich-vi-06-2026.csv}. */
    public static String csvFileName(YearMonth month) {
        return String.format("so-giao-dich-vi-%02d-%d.csv", month.getMonthValue(), month.getYear());
    }

    static String typeLabel(String type) {
        return switch (type) {
            case "SALE" -> "Bán hàng";
            case "RELEASE" -> "Tiền bán hàng về ví";
            case "PAYOUT" -> "Rút tiền";
            case "REFUND" -> "Hoàn tiền";
            case "RETURN_SHIPPING" -> "Ship trả hàng";
            default -> type;
        };
    }

    // ---------- SQL ----------

    /** Ba nguồn gộp bằng UNION ALL; {@code id} nhân 3 + độ lệch để không trùng giữa các nguồn (khóa dòng phía web). */
    private static final String ROWS = """
            WITH rows AS (
                SELECT e.id * 3 AS id, e.created_at, o.order_code AS reference_code, 'SALE' AS type,
                       CASE WHEN e.status = 'PENDING_FUNDING' THEN 'Bán hàng COD, chờ đơn vị vận chuyển nộp tiền'
                            ELSE 'Bán hàng, Genie đang giữ tiền' END AS description,
                       e.gross_amount, e.commission_fee AS commission_amount,
                       CASE WHEN e.status = 'REFUNDED' THEN 0 ELSE e.net_amount END AS net_amount,
                       CASE e.status WHEN 'RELEASED' THEN 'AVAILABLE' WHEN 'REFUNDED' THEN 'REFUNDED' ELSE 'HELD' END AS state
                FROM escrow_ledgers e JOIN orders o ON o.id = e.order_id
                WHERE e.vendor_id = :v
                  AND NOT (e.status = 'REFUNDED' AND e.gateway_funded_amount + e.cod_funded_amount = 0)
                UNION ALL
                SELECT t.id * 3 + 1, t.created_at, coalesce(t.reference_id, ''),
                       CASE t.type WHEN 'CREDIT_ESCROW_RELEASE' THEN 'RELEASE' WHEN 'CREDIT_ADJUSTMENT' THEN 'RELEASE'
                                   WHEN 'DEBIT_WITHDRAWAL' THEN 'PAYOUT' WHEN 'DEBIT_RETURN_SHIPPING' THEN 'RETURN_SHIPPING'
                                   WHEN 'DEBIT_DEBT_REPAYMENT' THEN 'RETURN_SHIPPING' ELSE 'REFUND' END,
                       CASE t.type WHEN 'CREDIT_ESCROW_RELEASE' THEN 'Đơn hoàn tất, tiền về ví'
                                   WHEN 'CREDIT_ADJUSTMENT' THEN 'Điều chỉnh tăng'
                                   WHEN 'DEBIT_WITHDRAWAL' THEN 'Rút tiền về ngân hàng'
                                   WHEN 'DEBIT_REFUND' THEN 'Hoàn tiền cho khách, trừ vào ví'
                                   WHEN 'DEBIT_RETURN_SHIPPING' THEN 'Phí ship trả hàng do lỗi của shop'
                                   WHEN 'DEBIT_DEBT_REPAYMENT' THEN t.note
                                   ELSE 'Điều chỉnh giảm' END,
                       t.amount, 0, t.amount,
                       CASE t.type WHEN 'DEBIT_WITHDRAWAL' THEN 'PAYOUT_DONE' WHEN 'DEBIT_REFUND' THEN 'REFUNDED'
                                   WHEN 'DEBIT_ADJUSTMENT' THEN 'REFUNDED' WHEN 'DEBIT_RETURN_SHIPPING' THEN 'DEDUCTED'
                                   WHEN 'DEBIT_DEBT_REPAYMENT' THEN 'DEDUCTED' ELSE 'AVAILABLE' END
                FROM wallet_transactions t JOIN vendor_wallets w ON w.id = t.wallet_id
                WHERE w.vendor_id = :v
                UNION ALL
                SELECT r.id * 3 + 2, r.requested_at, 'PAYOUT-' || lpad(r.id::text, 4, '0'), 'PAYOUT',
                       CASE r.status WHEN 'PENDING' THEN 'Rút tiền về ngân hàng (chờ duyệt)'
                                     ELSE 'Rút tiền về ngân hàng (đang chuyển khoản)' END,
                       -r.amount, 0, -r.amount, 'PAYOUT_PENDING'
                FROM withdrawal_requests r JOIN vendor_wallets w ON w.id = r.wallet_id
                WHERE w.vendor_id = :v AND r.status IN ('PENDING', 'APPROVED', 'PROCESSING')
            )
            """;

    private static String where(Filter f) {
        StringBuilder w = new StringBuilder(" WHERE created_at >= :from AND created_at < :to");
        if (f.type() != null) {
            w.append(" AND type = :type");
        }
        if (f.q() != null) {
            w.append(" AND reference_code ILIKE :q ESCAPE '\\'");
        }
        return w.toString();
    }

    private static MapSqlParameterSource params(long vendorUserId, Filter f) {
        MapSqlParameterSource p = new MapSqlParameterSource("v", vendorUserId)
                .addValue("from", ts(f.month().atDay(1).atStartOfDay(VN).toOffsetDateTime()))
                .addValue("to", ts(f.month().plusMonths(1).atDay(1).atStartOfDay(VN).toOffsetDateTime()))
                .addValue("type", f.type());
        if (f.q() != null) {
            p.addValue("q", "%" + f.q().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%");
        }
        return p;
    }

    private static StatementRow row(ResultSet rs) throws SQLException {
        return new StatementRow(rs.getLong("id"),
                rs.getObject("created_at", OffsetDateTime.class).atZoneSameInstant(VN).toOffsetDateTime(),
                rs.getString("reference_code"), rs.getString("type"), rs.getString("description"),
                money(rs.getBigDecimal("gross_amount")), money(rs.getBigDecimal("commission_amount")),
                money(rs.getBigDecimal("net_amount")), rs.getString("state"));
    }

    /** {@code 0071000006712 → "•••• •••• 6712"} — cùng khuôn {@code GET /seller/payout-account}. */
    static String maskAccount(String number) {
        String n = number == null ? "" : number.trim();
        return "•••• •••• " + (n.length() <= 4 ? n : n.substring(n.length() - 4));
    }

    private static Timestamp ts(OffsetDateTime t) {
        return Timestamp.from(t.toInstant());
    }

    static long money(BigDecimal x) {
        return x == null ? 0 : x.setScale(0, RoundingMode.HALF_UP).longValue();
    }
}
