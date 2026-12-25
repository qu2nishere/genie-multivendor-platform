// Đối soát ví / sổ cái hằng đêm, báo ESCROW_DISCREPANCY (UC-PAY-06; API 12.2; plan C3 D18, E03.03; plan sửa sổ cái L08)
package com.genie.payment.ledger.application;

import com.genie.notification.admin.application.AdminInboxFacade;
import com.genie.notification.admin.application.StaffAlertKind;
import com.genie.payment.wallet.application.WalletHasher;
import com.genie.payment.wallet.domain.VendorWallet;
import com.genie.payment.wallet.domain.VendorWalletRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 02:00 giờ Việt Nam: (a) hash số dư mọi ví shop; (b) số dư ví = Σ {@code wallet_transactions}; (c) Σ Nợ = Σ Có theo từng
 * {@code reference_id} của bút toán 2 ngày gần nhất; (d) tám phép kiểm của plan sửa sổ cái (L08.01) — câu SQL tương ứng ở
 * {@code scripts/sql/ledger-reconciliation.sql}. Lệch → <b>một</b> thông báo {@code ESCROW_DISCREPANCY} gom theo loại, mỗi
 * loại số lượng + tối đa 10 mã (L08.02). <b>Không</b> tự sửa — sổ cái chỉ ghi thêm, sai thì ghi bút toán đảo.
 */
@Component
public class LedgerReconciliationJob {

    private static final Logger log = LoggerFactory.getLogger(LedgerReconciliationJob.class);
    static final int WINDOW_DAYS = 2;
    static final int SAMPLE = 10;

    /** Mã phép kiểm (L08.01) — khóa của {@link Report#findings()}. */
    public static final String VENDOR_PAYABLE_MISMATCH = "VENDOR_PAYABLE_MISMATCH";
    public static final String CLOSED_ESCROW_LIABILITY = "CLOSED_ESCROW_LIABILITY";
    public static final String STUCK_HELD_ESCROW = "STUCK_HELD_ESCROW";
    public static final String UNMATCHED_OUTGOING = "UNMATCHED_OUTGOING";
    public static final String REFUND_PENDING_TOO_LONG = "REFUND_PENDING_TOO_LONG";
    public static final String LOST_WITHOUT_CLAIM = "LOST_WITHOUT_CLAIM";
    public static final String CLAIM_LEDGER_MISMATCH = "CLAIM_LEDGER_MISMATCH";
    public static final String CUSTOMER_REFUND_MISMATCH = "CUSTOMER_REFUND_MISMATCH";

    /**
     * Kết quả một lượt: id chủ shop (users.id) lệch hash, lệch tổng; mã tham chiếu bút toán lệch Nợ / Có; các phép kiểm mới —
     * mã phép kiểm → danh sách mã đối tượng lệch (đủ cả, bản tin chỉ in 10).
     */
    public record Report(List<Long> hashMismatchVendors, List<Long> sumMismatchVendors, List<String> unbalancedReferences,
                         Map<String, List<String>> findings) {

        public Report(List<Long> hashMismatchVendors, List<Long> sumMismatchVendors, List<String> unbalancedReferences) {
            this(hashMismatchVendors, sumMismatchVendors, unbalancedReferences, Map.of());
        }

        public boolean clean() {
            return hashMismatchVendors.isEmpty() && sumMismatchVendors.isEmpty() && unbalancedReferences.isEmpty()
                    && findings.values().stream().allMatch(List::isEmpty);
        }

        public List<String> of(String check) {
            return findings.getOrDefault(check, List.of());
        }
    }

    private final VendorWalletRepository wallets;
    private final WalletHasher hasher;
    private final JdbcTemplate jdbc;
    private final AdminInboxFacade alerts;
    private final Clock clock;

    public LedgerReconciliationJob(VendorWalletRepository wallets, WalletHasher hasher, JdbcTemplate jdbc,
                                   AdminInboxFacade alerts, Clock clock) {
        this.wallets = wallets;
        this.hasher = hasher;
        this.jdbc = jdbc;
        this.alerts = alerts;
        this.clock = clock;
    }

    @Scheduled(cron = "0 0 2 * * *", zone = "Asia/Ho_Chi_Minh")
    public void scheduled() {
        run();
    }

    public Report run() {
        List<Long> badHash = new ArrayList<>();
        for (VendorWallet w : wallets.findAll()) {
            if (!hasher.matches(w)) {
                badHash.add(w.getVendorId());
            }
        }
        List<Long> badSum = jdbc.queryForList("""
                SELECT w.vendor_id FROM vendor_wallets w
                LEFT JOIN (SELECT wallet_id, SUM(amount) AS s FROM wallet_transactions GROUP BY wallet_id) t ON t.wallet_id = w.id
                WHERE w.balance <> COALESCE(t.s, 0) ORDER BY w.vendor_id""", Long.class);
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<String> unbalanced = jdbc.queryForList("""
                SELECT reference_id FROM financial_ledger WHERE created_at >= ?
                GROUP BY reference_id HAVING SUM(debit) <> SUM(credit) ORDER BY reference_id""", String.class,
                now.minusDays(WINDOW_DAYS));
        Report r = new Report(badHash, badSum, unbalanced, checks(now));
        if (!r.clean()) {
            String content = digest(r);
            log.error("Đối soát sổ cái / ví phát hiện chênh lệch — {}", content);
            alerts.raiseNow(StaffAlertKind.ESCROW_DISCREPANCY, "Đối soát ví / sổ cái phát hiện chênh lệch",
                    content.length() > 2000 ? content.substring(0, 2000) + "…" : content, "/admin/ledger");
        }
        return r;
    }

    /** Tám phép kiểm (L08.01). Mốc giờ: {@code clock} cho cột theo đồng hồ nghiệp vụ, {@code now()} CSDL cho cột giờ hệ thống. */
    Map<String, List<String>> checks(OffsetDateTime now) {
        Map<String, List<String>> f = new LinkedHashMap<>();
        // ví và sổ lệch: số dư ví (balance chưa trừ phần đang chờ rút) = Σ Có − Nợ VENDOR_PAYABLE của shop
        f.put(VENDOR_PAYABLE_MISMATCH, ids("""
                SELECT w.vendor_id FROM vendor_wallets w
                LEFT JOIN (SELECT vendor_id, sum(credit) - sum(debit) AS p FROM financial_ledger
                           WHERE account = 'VENDOR_PAYABLE' AND vendor_id IS NOT NULL GROUP BY vendor_id) l
                       ON l.vendor_id = w.vendor_id
                WHERE w.balance <> coalesce(l.p, 0) ORDER BY w.vendor_id"""));
        // hoàn / giải ngân thiếu bút toán: ký quỹ đã đóng mà ESCROW_LIABILITY của đơn chưa về 0
        f.put(CLOSED_ESCROW_LIABILITY, ids("""
                SELECT e.order_id FROM escrow_ledgers e
                JOIN (SELECT order_id, sum(credit) - sum(debit) AS n FROM financial_ledger
                      WHERE account = 'ESCROW_LIABILITY' AND order_id IS NOT NULL GROUP BY order_id) l ON l.order_id = e.order_id
                WHERE e.status IN ('RELEASED', 'REFUNDED') AND l.n <> 0 ORDER BY e.order_id"""));
        // lỗi 1: ký quỹ HELD của đơn đã kết thúc, quá hạn giải ngân hơn 1 ngày (hoặc chưa từng có hạn).
        // Còn lệnh hoàn PENDING là đang chờ hoàn tiền cho khách, chờ lâu đã có REFUND_PENDING_TOO_LONG báo
        f.put(STUCK_HELD_ESCROW, ids("""
                SELECT e.order_id FROM escrow_ledgers e JOIN orders o ON o.id = e.order_id
                WHERE e.status = 'HELD' AND o.status IN ('COMPLETED', 'REFUNDED', 'CANCELLED', 'RETURNED_TO_VENDOR')
                  AND (e.release_eligible_at IS NULL OR e.release_eligible_at < ?)
                  AND NOT EXISTS (SELECT 1 FROM payment_refunds pr JOIN refund_requests rr ON rr.id = pr.refund_request_id
                                  WHERE rr.order_id = e.order_id AND pr.status = 'PENDING')
                ORDER BY e.order_id""", now.minusDays(1)));
        // lỗi 2: tiền ra mang mã của sàn mà chưa khớp quá 1 giờ (tiền ra không mã → IGNORED, không vào đây)
        f.put(UNMATCHED_OUTGOING, ids("""
                SELECT id FROM bank_transactions
                WHERE transfer_type = 'OUT' AND status = 'UNMATCHED' AND created_at < now() - interval '1 hour'
                ORDER BY id"""));
        // khách chờ tiền: lệnh hoàn còn chờ quá 3 ngày
        f.put(REFUND_PENDING_TOO_LONG, ids("""
                SELECT id FROM payment_refunds
                WHERE status = 'PENDING' AND created_at < now() - interval '3 days' ORDER BY id"""));
        // lỗi 3: vận đơn bị báo mất mà không có khoản đòi hãng
        f.put(LOST_WITHOUT_CLAIM, ids("""
                SELECT s.id FROM shipment_trackings s
                WHERE s.status = 'LOST' AND NOT EXISTS (SELECT 1 FROM carrier_claims c WHERE c.shipment_id = s.id)
                ORDER BY s.id"""));
        // chứng từ thiếu: Σ phần còn chờ của khoản đòi đang mở = số dư CARRIER_CLAIM_RECEIVABLE
        f.put(CLAIM_LEDGER_MISMATCH, totals("""
                SELECT (SELECT coalesce(sum(debit) - sum(credit), 0) FROM financial_ledger
                        WHERE account = 'CARRIER_CLAIM_RECEIVABLE') AS ledger,
                       (SELECT coalesce(sum(greatest(advanced_amount - compensated_amount, 0)), 0) FROM carrier_claims
                        WHERE status = 'OPEN') AS docs"""));
        // như trên cho lệnh hoàn trả trùng / trả trễ còn chờ
        f.put(CUSTOMER_REFUND_MISMATCH, totals("""
                SELECT (SELECT coalesce(sum(credit) - sum(debit), 0) FROM financial_ledger
                        WHERE account = 'CUSTOMER_REFUND_PAYABLE') AS ledger,
                       (SELECT coalesce(sum(amount), 0) FROM payment_refunds
                        WHERE purpose <> 'REFUND_REQUEST' AND status IN ('PENDING', 'FAILED')) AS docs"""));
        return f;
    }

    private List<String> ids(String sql, Object... args) {
        return jdbc.queryForList(sql, Long.class, args).stream().map(String::valueOf).toList();
    }

    /** Phép kiểm tổng: khớp → rỗng; lệch → một phần tử "sổ X ≠ chứng từ Y". */
    private List<String> totals(String sql) {
        return jdbc.query(sql, rs -> {
            rs.next();
            long ledger = rs.getBigDecimal("ledger").longValue();
            long docs = rs.getBigDecimal("docs").longValue();
            return ledger == docs ? List.<String>of() : List.of("sổ " + ledger + " ≠ chứng từ " + docs);
        });
    }

    /** Bản tin gọn: mỗi loại lệch một dòng, kèm số lượng và tối đa {@value #SAMPLE} mã. */
    static String digest(Report r) {
        List<String> parts = new ArrayList<>();
        line(parts, "Số dư ví có dấu hiệu bị sửa (chủ shop)", r.hashMismatchVendors().stream().map(String::valueOf).toList());
        line(parts, "Số dư ví khác tổng giao dịch (chủ shop)", r.sumMismatchVendors().stream().map(String::valueOf).toList());
        line(parts, "Bút toán lệch Nợ và Có", r.unbalancedReferences());
        r.findings().forEach((k, v) -> line(parts, LABELS.getOrDefault(k, k), v));
        return String.join(" · ", parts);
    }

    private static void line(List<String> parts, String label, List<String> codes) {
        if (codes.isEmpty()) {
            return;
        }
        List<String> sample = codes.size() > SAMPLE ? codes.subList(0, SAMPLE) : codes;
        parts.add(label + " (" + codes.size() + "): " + String.join(", ", sample) + (codes.size() > SAMPLE ? ", …" : ""));
    }

    static final Map<String, String> LABELS = Map.of(
            VENDOR_PAYABLE_MISMATCH, "Số dư ví khác sổ cái (chủ shop)",
            CLOSED_ESCROW_LIABILITY, "Đơn đã xong nhưng sổ cái còn ghi tiền đang giữ (đơn)",
            STUCK_HELD_ESCROW, "Tiền giữ quá lâu chưa trả shop (đơn)",
            UNMATCHED_OUTGOING, "Tiền ra chưa khớp quá 1 giờ (giao dịch)",
            REFUND_PENDING_TOO_LONG, "Lệnh hoàn chờ quá 3 ngày",
            LOST_WITHOUT_CLAIM, "Kiện thất lạc chưa mở khoản đòi hãng",
            CLAIM_LEDGER_MISMATCH, "Khoản đòi hãng khác sổ cái",
            CUSTOMER_REFUND_MISMATCH, "Lệnh hoàn khoản trả trùng khác sổ cái");
}
