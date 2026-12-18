// Định dạng tiền / ngày / số tài khoản cho email — cùng cách hiển thị với web shared/lib/format.ts (plan C11 G11, N4, N5)
package com.genie.common.mail;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Listener dựng biến email bằng các hàm này để mẫu chỉ in chuỗi đã định dạng (không tự tính, không lưu số thô cần
 * định dạng lại khi gửi lại từ outbox).
 */
public final class MailFormat {

    public static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    private MailFormat() {
    }

    /** {@code 1190750 → "1.190.750 ₫"}; âm có dấu "-". */
    public static String vnd(long amount) {
        String digits = Long.toString(Math.abs(amount));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) {
                sb.append('.');
            }
            sb.append(digits.charAt(i));
        }
        return (amount < 0 ? "-" : "") + sb + " ₫";
    }

    public static String vnd(BigDecimal amount) {
        return amount == null ? "" : vnd(amount.setScale(0, java.math.RoundingMode.HALF_UP).longValueExact());
    }

    /** Giờ Việt Nam {@code HH:mm dd/MM/yyyy}; {@code null → ""}. */
    public static String dateTime(OffsetDateTime t) {
        return t == null ? "" : t.atZoneSameInstant(VIETNAM).format(DATE_TIME);
    }

    /** Che giữa số tài khoản: {@code 0123456789 → "0123 •••• 789"}; ngắn hơn 7 ký tự chỉ giữ 3 số cuối. */
    public static String maskAccount(String number) {
        if (number == null || number.isBlank()) {
            return "";
        }
        String n = number.replaceAll("\\s+", "");
        if (n.length() < 7) {
            return "•••• " + n.substring(Math.max(0, n.length() - 3));
        }
        return n.substring(0, 4) + " •••• " + n.substring(n.length() - 3);
    }

    /** Che email cho log: {@code nguyenvana@gmail.com → "n***@gmail.com"}. */
    public static String maskEmail(String email) {
        if (email == null) {
            return "";
        }
        int at = email.indexOf('@');
        return at <= 0 ? "***" : email.charAt(0) + "***" + email.substring(at);
    }
}
