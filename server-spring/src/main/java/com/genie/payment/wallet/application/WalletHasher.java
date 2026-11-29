// Băm số dư ví shop chống sửa trực tiếp CSDL (ENTITY 6.4 balanceHash; TS 10; plan C3 N7, E04.04)
package com.genie.payment.wallet.application;

import com.genie.payment.wallet.domain.VendorWallet;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * {@code balance_hash = HMAC-SHA256(WALLET_HMAC_SECRET, "wallet:" + vendorId + ":" + balance + ":" + pendingWithdrawal)},
 * số dạng {@code 0.00}, hex chữ thường — cùng công thức với seed {@code R__seed_demo_30_shops.sql} (S03.06).
 */
@Component
public class WalletHasher {

    private final SecretKeySpec key;

    public WalletHasher(@Value("${genie.security.wallet-hmac-secret}") String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("Thiếu genie.security.wallet-hmac-secret (WALLET_HMAC_SECRET)");
        }
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    public String hash(long vendorUserId, BigDecimal balance, BigDecimal pendingWithdrawal) {
        String message = "wallet:" + vendorUserId + ":" + plain(balance) + ":" + plain(pendingWithdrawal);
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return HexFormat.of().formatHex(mac.doFinal(message.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public String hashOf(VendorWallet w) {
        return hash(w.getVendorId(), w.getBalance(), w.getPendingWithdrawal());
    }

    /** Hash đang lưu khớp số dư (so sánh hằng thời gian). */
    public boolean matches(VendorWallet w) {
        return w.getBalanceHash() != null && w.verifyHash(hashOf(w));
    }

    /** Ghi lại hash sau khi đổi số dư. */
    public void seal(VendorWallet w) {
        w.setBalanceHash(hashOf(w));
    }

    private static String plain(BigDecimal v) {
        return (v == null ? BigDecimal.ZERO : v).setScale(2, RoundingMode.UNNECESSARY).toPlainString();
    }
}
