// Khối VietQR của màn chuyển khoản (UC-PAY-01 b2 nhánh VietQR; API 6.10; plan C3 E06.01)
package com.genie.payment.sepay.application;

import com.genie.payment.vnpay.application.PaymentProperties;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import org.springframework.stereotype.Component;

/**
 * {@code qr_payload} = chuỗi VietQR chuẩn EMVCo (Napas — app ngân hàng quét được), {@code qr_image_url} = ảnh QR do
 * {@code qr.sepay.vn} dựng (web hiện ảnh này). Nội dung chuyển khoản = mã thanh toán {@code TR{id}} — SePay báo tiền vào kèm
 * nội dung này, webhook khớp theo mã (UC-PAY-03).
 * <p>{@code SEPAY_MODE=stub}: <b>không</b> dựng mã ngân hàng quét được, {@code simulated = true}. Số tài khoản lúc đó là số giả,
 * khách quét thử có thể chuyển tiền thật cho người lạ.
 */
@Component
public class VietQrBuilder {

    /** Khối {@code payment.vietqr} (snake_case qua Jackson). */
    public record VietQr(String bankName, String accountNumber, String accountName, long amount, String transferContent,
                         String qrPayload, String qrImageUrl, OffsetDateTime expiresAt, boolean simulated) {
    }

    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    private final PaymentProperties props;

    public VietQrBuilder(PaymentProperties props) {
        this.props = props;
    }

    public VietQr build(String transferContent, long amount, OffsetDateTime expiresAt) {
        PaymentProperties.Sepay s = props.sepay();
        OffsetDateTime expires = expiresAt == null ? null : expiresAt.atZoneSameInstant(VN).toOffsetDateTime();
        if (s.stub()) {
            return new VietQr(s.bankName(), s.accountNumber(), s.accountName(), amount, transferContent,
                    "GENIE-DEMO-" + transferContent, null, expires, true);
        }
        String image = "https://qr.sepay.vn/img?acc=" + enc(s.accountNumber()) + "&bank=" + enc(s.bankCode()) + "&amount="
                + amount + "&des=" + enc(transferContent);
        return new VietQr(s.bankName(), s.accountNumber(), s.accountName(), amount, transferContent,
                emvPayload(s.bankBin(), s.accountNumber(), amount, transferContent), image,
                expires, false);
    }

    /** VietQR (Napas 247, chuyển nhanh tới tài khoản): ID 00/01/38/53/54/58/62 + CRC16-CCITT ở ID 63. */
    static String emvPayload(String bankBin, String accountNumber, long amount, String content) {
        String beneficiary = tlv("00", bankBin) + tlv("01", accountNumber);
        String merchant = tlv("00", "A000000727") + tlv("01", beneficiary) + tlv("02", "QRIBFTTA");
        String additional = tlv("08", content);
        String body = tlv("00", "01") + tlv("01", "12") + tlv("38", merchant) + tlv("53", "704")
                + tlv("54", String.valueOf(amount)) + tlv("58", "VN") + tlv("62", additional) + "6304";
        return body + crc16(body);
    }

    static String tlv(String id, String value) {
        String v = value == null ? "" : value;
        return id + String.format("%02d", v.length()) + v;
    }

    /** CRC-16/CCITT-FALSE (đa thức 0x1021, khởi tạo 0xFFFF) — hex 4 ký tự HOA. */
    static String crc16(String data) {
        int crc = 0xFFFF;
        for (byte b : data.getBytes(StandardCharsets.UTF_8)) {
            crc ^= (b & 0xFF) << 8;
            for (int i = 0; i < 8; i++) {
                crc = (crc & 0x8000) != 0 ? (crc << 1) ^ 0x1021 : crc << 1;
                crc &= 0xFFFF;
            }
        }
        return String.format("%04X", crc);
    }

    private static String enc(String v) {
        return URLEncoder.encode(v == null ? "" : v, StandardCharsets.UTF_8);
    }
}
