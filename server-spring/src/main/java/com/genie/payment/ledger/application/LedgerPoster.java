// Ghi sổ cái kép chỉ ghi thêm (UC-PAY-06; ENTITY 6.7 f; plan C3 D14, N6, E03.02)
package com.genie.payment.ledger.application;

import com.genie.payment.ledger.domain.FinancialLedger;
import com.genie.payment.ledger.domain.FinancialLedgerRepository;
import com.genie.payment.ledger.domain.LedgerAccount;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cửa ghi sổ cái duy nhất cho mọi chuỗi (README ngày mục 4): bắt buộc chạy TRONG transaction nghiệp vụ
 * ({@code MANDATORY} — rollback nghiệp vụ thì bút toán cũng mất). Khóa tư vấn theo tài khoản (theo thứ tự tên — không
 * deadlock) để {@code balance_after} (số dư lũy kế Nợ − Có của tài khoản đó) không lệch khi hai nhóm ghi cùng lúc.
 */
@Component
public class LedgerPoster {

    private final FinancialLedgerRepository ledger;
    private final JdbcTemplate jdbc;

    public LedgerPoster(FinancialLedgerRepository ledger, JdbcTemplate jdbc) {
        this.ledger = ledger;
        this.jdbc = jdbc;
    }

    /** Ghi một nhóm đã cân (dựng bằng {@link LedgerGroup.Builder#build()}); nhóm rỗng → không làm gì. */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<FinancialLedger> post(LedgerGroup group) {
        if (group.isEmpty()) {
            return List.of();
        }
        TreeSet<String> accounts = new TreeSet<>();
        group.lines().forEach(l -> accounts.add(l.account().name()));
        Map<String, BigDecimal> balance = new HashMap<>();
        for (String account : accounts) {
            jdbc.queryForList("SELECT pg_advisory_xact_lock(hashtext(?))", "ledger:" + account);
            balance.put(account, lastBalance(account));
        }
        List<FinancialLedger> rows = new ArrayList<>();
        for (LedgerGroup.Line line : group.lines()) {
            String account = line.account().name();
            BigDecimal after = balance.get(account).add(line.debit()).subtract(line.credit());
            balance.put(account, after);
            FinancialLedger row = FinancialLedger.entry(line.event(), account, line.debit(), line.credit(),
                    group.referenceId());
            row.setOrderId(group.orderId());
            row.setVendorId(group.vendorId());
            row.setBalanceAfter(after);
            rows.add(row);
        }
        return ledger.saveAll(rows);
    }

    /** Số dư lũy kế hiện tại của một tài khoản (Nợ − Có). */
    public BigDecimal balanceOf(LedgerAccount account) {
        return lastBalance(account.name());
    }

    private BigDecimal lastBalance(String account) {
        List<BigDecimal> last = jdbc.queryForList(
                "SELECT balance_after FROM financial_ledger WHERE account = ? ORDER BY seq DESC LIMIT 1",
                BigDecimal.class, account);
        return last.isEmpty() ? BigDecimal.ZERO.setScale(2) : last.get(0);
    }
}
