// Mã của lệnh rút tiền — hiển thị PAYOUT-0012, nội dung chuyển khoản TRWD0012 (API_SPEC 10.10, 11.6; plan C9 D8)
package com.genie.payment.wallet.application;

import com.genie.payment.sepay.application.ContentCodeParser;

/**
 * Không lưu cột mã riêng: suy ra từ {@code withdrawal_requests.id} (đệm 4 chữ số). {@link ContentCodeParser} đọc được
 * {@code TRWD0012} → id 12 khi SePay báo tiền ra.
 */
public final class WithdrawalCodes {

    public static final String CODE_PREFIX = "PAYOUT-";

    private WithdrawalCodes() {
    }

    /** {@code 12 → "PAYOUT-0012"} — mã hiển thị trên Seller Center / Admin. */
    public static String code(long id) {
        return CODE_PREFIX + pad(id);
    }

    /** {@code 12 → "TRWD0012"} — nội dung chuyển khoản Finance Officer phải ghi. */
    public static String transferContent(long id) {
        return ContentCodeParser.WITHDRAWAL + pad(id);
    }

    /** {@code ("Vietcombank", "0071000006712") → "Vietcombank ••6712"} — danh sách / phản hồi tạo lệnh. */
    public static String bankMasked(String bankName, String accountNumber) {
        String n = accountNumber == null ? "" : accountNumber.trim();
        return (bankName == null ? "" : bankName) + " ••" + (n.length() <= 4 ? n : n.substring(n.length() - 4));
    }

    static String pad(long id) {
        return String.format("%04d", id);
    }
}
