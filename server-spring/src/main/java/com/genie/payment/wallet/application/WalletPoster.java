// Cửa ghi ví shop duy nhất (ENTITY 6.4, 6.5; TS 10; plan C3 N7, D16, E04.04) — C8 / C9 gọi lại, không tự sửa vendor_wallets
package com.genie.payment.wallet.application;

import com.genie.notification.admin.application.AdminInboxFacade;
import com.genie.notification.admin.application.StaffAlertKind;
import com.genie.payment.wallet.domain.VendorWallet;
import com.genie.payment.wallet.domain.VendorWalletRepository;
import com.genie.payment.wallet.domain.WalletReferenceType;
import com.genie.payment.wallet.domain.WalletTransaction;
import com.genie.payment.wallet.domain.WalletTransactionRepository;
import com.genie.payment.wallet.domain.WalletTransactionType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mọi thay đổi số dư: khóa ví {@code SELECT … FOR UPDATE} → kiểm {@code balance_hash} (lệch = có người sửa CSDL → báo Admin,
 * từ chối) → đổi số dư → ghi lại hash → một dòng {@code wallet_transactions} ({@code balance_before / after}). Bắt buộc chạy
 * trong transaction nghiệp vụ ({@code MANDATORY}). Ví chưa có (shop cũ trước C3) → tạo ví 0₫.
 */
@Component
public class WalletPoster {

    /** Ví bị sửa trực tiếp CSDL — thao tác bị từ chối (đối soát đêm cũng báo). */
    public static class WalletIntegrityException extends IllegalStateException {
        public WalletIntegrityException(long vendorUserId) {
            super("Số dư ví của shop " + vendorUserId + " không khớp hash — nghi bị sửa trực tiếp CSDL");
        }
    }

    private final VendorWalletRepository wallets;
    private final WalletTransactionRepository transactions;
    private final WalletHasher hasher;
    private final AdminInboxFacade alerts;

    public WalletPoster(VendorWalletRepository wallets, WalletTransactionRepository transactions, WalletHasher hasher,
                        AdminInboxFacade alerts) {
        this.wallets = wallets;
        this.transactions = transactions;
        this.hasher = hasher;
        this.alerts = alerts;
    }

    /** Cộng ví (giải ngân ký quỹ, điều chỉnh tăng). */
    @Transactional(propagation = Propagation.MANDATORY)
    public WalletTransaction credit(long vendorUserId, BigDecimal amount, WalletTransactionType type,
                                    WalletReferenceType refType, String reference, String note) {
        BigDecimal a = positive(amount);
        VendorWallet w = lockedVerified(vendorUserId);
        w.credit(a);
        hasher.seal(w);
        wallets.save(w);
        WalletTransaction t = WalletTransaction.credit(w, type, a, refType, reference);
        t.setNote(note);
        return transactions.save(t);
    }

    /** Trừ ví (thu hồi khi hoàn tiền sau giải ngân — C8; điều chỉnh giảm); không đủ khả dụng → {@code GNE-WAL-4001}. */
    @Transactional(propagation = Propagation.MANDATORY)
    public WalletTransaction debit(long vendorUserId, BigDecimal amount, WalletTransactionType type,
                                   WalletReferenceType refType, String reference, String note) {
        BigDecimal a = positive(amount);
        VendorWallet w = lockedVerified(vendorUserId);
        w.debit(a);
        hasher.seal(w);
        wallets.save(w);
        WalletTransaction t = WalletTransaction.debit(w, type, a, refType, reference);
        t.setNote(note);
        return transactions.save(t);
    }

    /** Tạo ví 0₫ nếu shop chưa có (idempotent — UNIQUE vendor_id). */
    @Transactional(propagation = Propagation.REQUIRED)
    public void ensureWallet(long vendorUserId) {
        // existsBy… thay vì findBy…: không nạp ví (chưa khóa) vào persistence context trước lockByVendorId
        if (!wallets.existsByVendorId(vendorUserId)) {
            wallets.insertIfAbsent(vendorUserId, hasher.hash(vendorUserId, BigDecimal.ZERO, BigDecimal.ZERO));
        }
    }

    private VendorWallet lockedVerified(long vendorUserId) {
        ensureWallet(vendorUserId);
        VendorWallet w = wallets.lockByVendorId(vendorUserId)
                .orElseThrow(() -> new IllegalStateException("Không tạo được ví của shop " + vendorUserId));
        if (!hasher.matches(w)) {
            alerts.raiseNow(StaffAlertKind.ESCROW_DISCREPANCY, "Ví shop lệch hash — đã chặn biến động số dư",
                    "Ví của shop (users.id " + vendorUserId + ") có balance_hash không khớp số dư. Kiểm tra lịch sử sửa "
                            + "CSDL trước khi mở lại.", "/admin/finance/ledger");
            throw new WalletIntegrityException(vendorUserId);
        }
        return w;
    }

    private static BigDecimal positive(BigDecimal amount) {
        BigDecimal a = amount.setScale(2, RoundingMode.UNNECESSARY);
        if (a.signum() <= 0) {
            throw new IllegalArgumentException("Số tiền biến động ví phải > 0");
        }
        return a;
    }
}
