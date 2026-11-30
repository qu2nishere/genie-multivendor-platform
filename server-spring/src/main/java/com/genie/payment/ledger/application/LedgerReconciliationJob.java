// Đối soát ví / sổ cái hằng đêm, báo ESCROW_DISCREPANCY (UC-PAY-06; API 12.2; plan C3 D18, E03.03)
package com.genie.payment.ledger.application;

import com.genie.notification.admin.application.AdminInboxFacade;
import com.genie.notification.admin.application.StaffAlertKind;
import com.genie.payment.wallet.application.WalletHasher;
import com.genie.payment.wallet.domain.VendorWallet;
import com.genie.payment.wallet.domain.VendorWalletRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 02:00 giờ Việt Nam: (a) hash số dư mọi ví shop; (b) số dư ví = Σ {@code wallet_transactions}; (c) Σ Nợ = Σ Có theo từng
 * {@code reference_id} của bút toán 2 ngày gần nhất. Lệch → một thông báo {@code ESCROW_DISCREPANCY} cho Admin + log ERROR.
 * <b>Không</b> tự sửa — Staff điều tra (sổ cái chỉ ghi thêm, sai thì ghi bút toán đảo).
 */
@Component
public class LedgerReconciliationJob {

    private static final Logger log = LoggerFactory.getLogger(LedgerReconciliationJob.class);
    static final int WINDOW_DAYS = 2;

    /** Kết quả một lượt: id chủ shop (users.id) lệch hash, lệch tổng; mã tham chiếu bút toán lệch Nợ / Có. */
    public record Report(List<Long> hashMismatchVendors, List<Long> sumMismatchVendors, List<String> unbalancedReferences) {
        public boolean clean() {
            return hashMismatchVendors.isEmpty() && sumMismatchVendors.isEmpty() && unbalancedReferences.isEmpty();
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
        OffsetDateTime since = OffsetDateTime.now(clock).minusDays(WINDOW_DAYS);
        List<String> unbalanced = jdbc.queryForList("""
                SELECT reference_id FROM financial_ledger WHERE created_at >= ?
                GROUP BY reference_id HAVING SUM(debit) <> SUM(credit) ORDER BY reference_id""", String.class, since);
        Report r = new Report(badHash, badSum, unbalanced);
        if (!r.clean()) {
            String content = "Ví lệch hash: " + badHash + " · ví lệch tổng giao dịch: " + badSum
                    + " · bút toán lệch Nợ/Có: " + unbalanced;
            log.error("Đối soát sổ cái / ví phát hiện chênh lệch — {}", content);
            alerts.raiseNow(StaffAlertKind.ESCROW_DISCREPANCY, "Đối soát ví / sổ cái phát hiện chênh lệch",
                    content.length() > 2000 ? content.substring(0, 2000) + "…" : content, "/admin/finance/ledger");
        }
        return r;
    }
}
