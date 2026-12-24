// Tách mã nghiệp vụ trong nội dung chuyển khoản (UC-PAY-03 nhánh SePay; ENTITY 6.9; plan C3 D9, E06.03)
package com.genie.payment.sepay.application;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ngân hàng hay chèn thêm chữ / dấu cách / dấu chấm vào nội dung ("TR 123", "tr.123 Nguyen Van A") — chuẩn hóa chữ HOA, bỏ
 * mọi ký tự không phải chữ / số, rồi thử lần lượt {@code TRRF\d+} (hoàn tiền — C8) → {@code TRWD\d+} (rút tiền — C9) →
 * {@code TRDP\d+} (hoàn trả trùng — V44) → {@code TRST\d+} (trả hãng — V45) → {@code TR\d+} (thanh toán — C3) để {@code TRRF12} không bị hiểu là {@code TR}.
 */
public final class ContentCodeParser {

    public static final String PAYMENT = "TR";
    public static final String REFUND = "TRRF";
    public static final String WITHDRAWAL = "TRWD";
    /** Hoàn khoản khách trả trùng / trả trễ (plan sửa sổ cái L05.03). */
    public static final String CUSTOMER_REFUND = "TRDP";
    /** Sàn trả phí ship cho hãng theo phiếu tất toán (plan sửa sổ cái L06.04). */
    public static final String SETTLEMENT = "TRST";

    /** Mã đã tách: tiền tố + id. */
    public record ParsedCode(String prefix, long id) {
        public String text() {
            return prefix + id;
        }
    }

    private static final Pattern REFUND_RE = Pattern.compile("TRRF(\\d{1,18})");
    private static final Pattern WITHDRAWAL_RE = Pattern.compile("TRWD(\\d{1,18})");
    private static final Pattern CUSTOMER_REFUND_RE = Pattern.compile("TRDP(\\d{1,18})");
    private static final Pattern SETTLEMENT_RE = Pattern.compile("TRST(\\d{1,18})");
    private static final Pattern PAYMENT_RE = Pattern.compile("TR(\\d{1,18})");

    /** Mã đơn {@code TR-yyyyMMdd-NNNNNN} hãng hay ghi khi nộp tiền COD: cùng chữ TR nhưng không phải mã thanh toán. */
    private static final Pattern ORDER_CODE_RE = Pattern.compile("TR20\\d{2}(0[1-9]|1[0-2])(0[1-9]|[12]\\d|3[01])\\d{6}");

    private ContentCodeParser() {
    }

    /** Thử {@code content} trước, rồi {@code code} (SePay tự nhận diện) — rỗng khi không có mã nào. */
    public static Optional<ParsedCode> parse(String content, String code) {
        return first(content).or(() -> first(code));
    }

    private static Optional<ParsedCode> first(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String s = raw.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        s = ORDER_CODE_RE.matcher(s).replaceAll(" ");
        for (var entry : new Object[][] {{REFUND, REFUND_RE}, {WITHDRAWAL, WITHDRAWAL_RE},
                {CUSTOMER_REFUND, CUSTOMER_REFUND_RE}, {SETTLEMENT, SETTLEMENT_RE}, {PAYMENT, PAYMENT_RE}}) {
            Matcher m = ((Pattern) entry[1]).matcher(s);
            if (m.find()) {
                try {
                    return Optional.of(new ParsedCode((String) entry[0], Long.parseLong(m.group(1))));
                } catch (NumberFormatException e) {
                    return Optional.empty();
                }
            }
        }
        return Optional.empty();
    }
}
