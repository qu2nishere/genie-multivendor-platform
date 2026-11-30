package com.genie.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.genie.support.IntegrationTestBase;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;

/** UC-PAY-06 ràng buộc — sổ cái chỉ ghi thêm: trigger V28 chặn UPDATE / DELETE (plan C3 D14, E02.04). */
class LedgerAppendOnlyIT extends IntegrationTestBase {

    @Test
    void ledgerRowsCannotBeUpdatedOrDeleted() {
        String ref = "test-" + UUID.randomUUID();
        // một cặp cân (Nợ = Có) để đối soát đêm không báo lệch vì dữ liệu của test này
        jdbc.update("INSERT INTO financial_ledger (event_type, reference_id, account, debit, credit, balance_after, created_at) "
                + "VALUES ('ESCROW_IN', ?, 'TEST_DEBIT', 1000, 0, 1000, now()), "
                + "('ESCROW_IN', ?, 'TEST_CREDIT', 0, 1000, -1000, now())", ref, ref);
        Long seq = jdbc.queryForObject("SELECT min(seq) FROM financial_ledger WHERE reference_id = ?", Long.class, ref);

        assertThatThrownBy(() -> jdbc.update("UPDATE financial_ledger SET debit = 1 WHERE seq = ?", seq))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("chỉ ghi thêm");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM financial_ledger WHERE seq = ?", seq))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("chỉ ghi thêm");
        assertThat(jdbc.queryForObject("SELECT debit FROM financial_ledger WHERE seq = ?", Long.class, seq))
                .isEqualTo(1000L);
    }
}
