package com.genie.payment.vnpay.application;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Cấu hình {@code genie.payment.*} (UC-PAY-01, 03; plan C3 D3; docs/cau-hinh-moi-truong.md 6.5).
 *
 * <p>Hai cổng có công tắc riêng ({@code VNPAY_MODE}, {@code SEPAY_MODE}; để trống = theo {@code PAYMENT_MODE}): {@code http} =
 * cổng thật / sandbox, {@code stub} = bản giả lập của backend, đi qua đúng đường IPN / webhook thật.
 *
 * @param apiBaseUrl địa chỉ backend mà trình duyệt mở được — trang giả lập VNPay ở chế độ stub ({@code PUBLIC_API_URL})
 */
@ConfigurationProperties(prefix = "genie.payment")
public record PaymentProperties(
        @DefaultValue("http://localhost:8080") String apiBaseUrl,
        @DefaultValue Vnpay vnpay,
        @DefaultValue Sepay sepay) {

    private static boolean isStub(String mode) {
        return "stub".equalsIgnoreCase(mode);
    }

    /**
     * @param mode       {@code VNPAY_MODE}
     * @param payUrl     cổng thanh toán ({@code VNPAY_URL})
     * @param returnUrl  Return URL của <b>backend</b> ({@code /api/v1/payments/vnpay/return}) — VNPay đưa trình duyệt về đây
     * @param feePercent phí cổng sàn chịu (%) — {@code > 0} mới ghi bút toán {@code GATEWAY_FEE}
     * @param apiUrl     API hoàn tiền / truy vấn ({@code VNPAY_API_URL} — plan C8 D10)
     * @param minAmount  số tiền nhỏ nhất cổng nhận ({@code VNPAY_MIN_AMOUNT})
     */
    public record Vnpay(
            @DefaultValue("http") String mode,
            @DefaultValue("") String tmnCode,
            @DefaultValue("") String hashSecret,
            @DefaultValue("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html") String payUrl,
            @DefaultValue("http://localhost:8080/api/v1/payments/vnpay/return") String returnUrl,
            @DefaultValue("0") BigDecimal feePercent,
            @DefaultValue("https://sandbox.vnpayment.vn/merchant_webapi/api/transaction") String apiUrl,
            @DefaultValue("5000") long minAmount) {

        public boolean stub() {
            return isStub(mode);
        }
    }

    /**
     * @param mode          {@code SEPAY_MODE}
     * @param apiKey        khóa của webhook SePay ({@code Authorization: Apikey …})
     * @param accountNumber số tài khoản nhận tiền của sàn (màn VietQR)
     * @param bankCode      mã ngân hàng cho ảnh QR {@code qr.sepay.vn}
     * @param bankBin       mã BIN Napas cho chuỗi VietQR EMVCo
     * @param minAmount     số tiền nhỏ nhất cho chuyển khoản VietQR ({@code VIETQR_MIN_AMOUNT})
     */
    public record Sepay(
            @DefaultValue("http") String mode,
            @DefaultValue("") String apiKey,
            @DefaultValue("") String accountNumber,
            @DefaultValue("GENIE GIU TIEN") String accountName,
            @DefaultValue("MB Bank") String bankName,
            @DefaultValue("MB") String bankCode,
            @DefaultValue("970422") String bankBin,
            @DefaultValue("1000") long minAmount) {

        public boolean stub() {
            return isStub(mode);
        }
    }
}
