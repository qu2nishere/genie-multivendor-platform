// Chặn xóa tài khoản khi shop còn tiền trên sàn — UC-AUTH-10 (tiền điều kiện "ví shop phải bằng 0"; API_SPEC 3.5)
package com.genie.payment.wallet.application;

import com.genie.auth.deletion.application.AccountDeletionBlocker;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Module payment cài cổng {@link AccountDeletionBlocker}: số dư ví (đã gồm phần đang chờ rút) hoặc ký quỹ chưa giải ngân
 * còn lớn hơn 0 → {@code 409 GNE-USR-4091 {wallet_balance, escrow_held}}. Ẩn danh xóa email và tài khoản nhận tiền nên
 * tiền còn lại sẽ không trả cho ai được. Người mua không có ví nên không bị ảnh hưởng.
 */
@Component
public class WalletAccountDeletionBlocker implements AccountDeletionBlocker {

    private final JdbcTemplate jdbc;

    public WalletAccountDeletionBlocker(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Map<String, Object> blockingDetails(long userId) {
        BigDecimal wallet = sum("SELECT coalesce(sum(balance), 0) FROM vendor_wallets WHERE vendor_id = ?", userId);
        BigDecimal held = sum("SELECT coalesce(sum(net_amount), 0) FROM escrow_ledgers WHERE vendor_id = ? "
                + "AND status IN ('HELD', 'FROZEN', 'DISPUTED')", userId);
        Map<String, Object> details = new LinkedHashMap<>();
        if (wallet.signum() > 0) {
            details.put("wallet_balance", wallet.longValue());
        }
        if (held.signum() > 0) {
            details.put("escrow_held", held.longValue());
        }
        return details;
    }

    private BigDecimal sum(String sql, long userId) {
        return jdbc.queryForObject(sql, BigDecimal.class, userId);
    }
}
