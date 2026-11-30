package com.genie.payment.ledger;

import static org.assertj.core.api.Assertions.assertThat;

import com.genie.payment.ledger.application.LedgerReconciliationJob;
import com.genie.payment.wallet.application.WalletHasher;
import com.genie.support.OrderTestData;
import com.genie.support.IntegrationTestBase;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** UC-PAY-06 — đối soát hằng đêm phát hiện ví bị sửa tay / bút toán lệch và báo Admin (plan C3 D18, E03.04). */
class LedgerReconciliationIT extends IntegrationTestBase {

    @Autowired
    LedgerReconciliationJob job;

    @Autowired
    WalletHasher hasher;

    private long walletFor(long vendor, long balance) {
        jdbc.update("INSERT INTO vendor_wallets (vendor_id, balance, pending_withdrawal, balance_hash, version, created_at, "
                + "updated_at) VALUES (?, ?, 0, ?, 0, now(), now()) ON CONFLICT (vendor_id) DO NOTHING", vendor, balance,
                hasher.hash(vendor, BigDecimal.valueOf(balance), BigDecimal.ZERO));
        return vendor;
    }

    @Test
    void tamperedWalletAndUnbalancedEntriesAreReported() {
        OrderTestData data = new OrderTestData(jdbc);
        long honest = walletFor(data.shop(), 0);
        long tampered = walletFor(data.shop(), 0);
        jdbc.update("UPDATE vendor_wallets SET balance = 5000000 WHERE vendor_id = ?", tampered);   // sửa tay CSDL
        String ref = "unbalanced-" + UUID.randomUUID();
        jdbc.update("INSERT INTO financial_ledger (event_type, reference_id, account, debit, credit, balance_after, created_at) "
                + "VALUES ('REFUND', ?, 'TEST_ONLY', 500, 0, 500, now())", ref);
        int alertsBefore = jdbc.queryForObject(
                "SELECT count(*) FROM admin_notifications WHERE type = 'ESCROW_DISCREPANCY'", Integer.class);

        LedgerReconciliationJob.Report r = job.run();

        assertThat(r.hashMismatchVendors()).contains(tampered).doesNotContain(honest);
        assertThat(r.sumMismatchVendors()).contains(tampered).doesNotContain(honest);
        assertThat(r.unbalancedReferences()).contains(ref);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM admin_notifications WHERE type = 'ESCROW_DISCREPANCY'",
                Integer.class)).isEqualTo(alertsBefore + 1);
    }
}
