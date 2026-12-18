// Cổng khớp một giao dịch ngân hàng SePay với nghiệp vụ (ENTITY 6.9; README ngày mục 4; plan C3 D8, E06.03)
package com.genie.payment.sepay.application;

import java.time.OffsetDateTime;

/**
 * Mỗi chuỗi đăng ký một bộ khớp (bean): C3 thanh toán VietQR ({@code TR}), C4 đối soát COD (tiền vào từ hãng), C8 hoàn tiền
 * ({@code TRRF}), C9 rút tiền ({@code TRWD}). Router gọi {@link #match} trong transaction của webhook, sau khi dòng
 * {@code bank_transactions} đã được ghi; trả DTO (module khác không chạm {@code payment..domain}).
 */
public interface BankTransferMatcher {

    /**
     * Một giao dịch ngân hàng nhìn từ phía bộ khớp.
     *
     * @param direction  {@code IN} / {@code OUT}
     * @param codePrefix {@code TR / TRRF / TRWD} hoặc {@code null} khi nội dung không có mã
     */
    record Incoming(long bankTransactionId, long sepayId, String direction, long amount, String content,
                    String referenceCode, String accountNumber, OffsetDateTime transactionDate, String codePrefix,
                    Long codeId, String rawJson) {
    }

    /** Kết quả khớp: {@code matchedType} ∈ {@code PAYMENT, COD_REMITTANCE, REFUND, WITHDRAWAL}. */
    record Result(boolean matched, String matchedType, Long matchedId, String note) {
        public static Result matched(String type, long id) {
            return new Result(true, type, id, null);
        }

        public static Result matched(String type, long id, String note) {
            return new Result(true, type, id, note);
        }

        public static Result unmatched(String note) {
            return new Result(false, null, null, note);
        }
    }

    boolean supports(Incoming in);

    Result match(Incoming in);
}
