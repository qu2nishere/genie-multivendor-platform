// Cổng gọi API hoàn tiền / truy vấn của VNPay (UC-SUP-04; plan C8 D10, U05.01) — test thay bằng bản giả
package com.genie.payment.vnpay.application;

/**
 * Gọi ngoài transaction CSDL (plan C8 N4). Lỗi mạng / cổng trả mã khác {@code 00} → {@link Outcome#failed}; không ném lỗi.
 */
public interface VnpayRefundGateway {

    /**
     * @param requestId       {@code vnp_RequestId} duy nhất cho mỗi lần gọi
     * @param txnRef          {@code vnp_TxnRef} của giao dịch gốc ({@code TR{id}})
     * @param transactionNo   {@code vnp_TransactionNo} VNPay cấp lúc thanh toán
     * @param transactionDate {@code vnp_PayDate} của giao dịch gốc ({@code yyyyMMddHHmmss}, giờ Việt Nam)
     * @param amount          số tiền hoàn (VND)
     * @param full            hoàn toàn bộ giao dịch ({@code 02}) hay một phần ({@code 03})
     */
    record RefundCall(String requestId, String txnRef, String transactionNo, String transactionDate, long amount,
                      boolean full, String orderInfo, String createdBy, String ipAddr) {
    }

    record QueryCall(String requestId, String txnRef, String transactionDate, String orderInfo, String ipAddr) {
    }

    enum Result { SUCCESS, PENDING, FAILED }

    /** Kết quả gọi cổng: {@code code} = {@code vnp_ResponseCode} (hoặc mã nội bộ khi lỗi mạng / chữ ký). */
    record Outcome(Result result, String code, String gatewayRefundId, String message) {

        public static Outcome success(String gatewayRefundId) {
            return new Outcome(Result.SUCCESS, "00", gatewayRefundId, null);
        }

        public static Outcome pending(String code, String message) {
            return new Outcome(Result.PENDING, code, null, message);
        }

        public static Outcome failed(String code, String message) {
            return new Outcome(Result.FAILED, code, null, message);
        }
    }

    Outcome refund(RefundCall call);

    Outcome query(QueryCall call);
}
