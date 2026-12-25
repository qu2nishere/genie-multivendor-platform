package com.genie.order.checkout.application;

import com.genie.common.domain.PaymentMethod;
import java.time.OffsetDateTime;

/**
 * Cổng khởi tạo thanh toán online cho một phiên checkout (API 6.10 khối {@code payment}; plan C2 D3). Chuỗi C3
 * (UC-PAY-01 — VNPay / VietQR + SePay) cài bản thật ({@code GatewayPaymentInitiator}); bản mặc định ({@link CheckoutPorts})
 * trả khối {@code payment} không có liên kết / mã QR — đủ để kiểm cron hủy phiên bỏ dở (UC-ORD-08).
 */
public interface PaymentInitiator {

    /** Phiên cần thanh toán: id, mã {@code CS-…}, số tiền (VND), hạn giữ chỗ, URL quay lại của client. */
    record PaymentRequest(long sessionId, String sessionCode, long userId, long amount, PaymentMethod method,
                          OffsetDateTime expiresAt, String returnUrl) {
    }

    /**
     * Khối {@code payment} (API 6.10, 6.11): VNPAY → {@code payment_url}; VIETQR → {@code vietqr}; COD → chỉ {@code method}.
     * {@code status} = trạng thái giao dịch mới nhất ({@code PENDING / SUCCESS / FAILED / CANCELLED / EXPIRED}; plan C3).
     */
    record Payment(String method, String paymentUrl, Object vietqr, String status) {
        public static Payment cod() {
            return new Payment(PaymentMethod.COD.name(), null, null, null);
        }
    }

    /**
     * Lấy hoặc tạo giao dịch đang chờ cho phiên theo phương thức (gọi lại cùng phương thức → trả lại đúng giao dịch đó —
     * 6.10 gửi lại cùng Idempotency-Key không sinh giao dịch mới; plan C3 D2).
     */
    Payment initiate(PaymentRequest request);

    /** Khối {@code payment} của giao dịch mới nhất, chỉ đọc (6.11) — không tạo giao dịch. Mặc định: không có. */
    default Payment current(long sessionId, PaymentMethod method) {
        return null;
    }

    /** Số tiền nhỏ nhất phương thức nhận (VND); {@code 0} = không đặt mức (policy thanh toán tối thiểu mục 4). */
    default long minAmount(PaymentMethod method) {
        return 0;
    }

    /** Hủy mọi giao dịch còn chờ của phiên (đổi phương thức / thanh toán lại — 6.12). Mặc định: không làm gì. */
    default void cancelPending(long sessionId, String reason) {
    }
}
