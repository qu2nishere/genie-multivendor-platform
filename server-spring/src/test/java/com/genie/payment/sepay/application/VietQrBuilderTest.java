package com.genie.payment.sepay.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.genie.payment.vnpay.application.PaymentProperties;
import org.junit.jupiter.api.Test;

/** Chuỗi VietQR (EMVCo) + CRC16-CCITT-FALSE — vector tính độc lập (plan C3 E06.07). */
class VietQrBuilderTest {

    @Test
    void crcMatchesTheStandardCheckValue() {
        assertThat(VietQrBuilder.crc16("123456789")).isEqualTo("29B1");
    }

    @Test
    void payloadMatchesAnIndependentlyComputedVector() {
        assertThat(VietQrBuilder.emvPayload("970422", "0001234567890", 1_190_750, "TR42")).isEqualTo(
                "00020101021238570010A00000072701270006970422011300012345678900208QRIBFTTA5303704540711907505802VN"
                        + "62080804TR426304A2F4");
    }

    @Test
    void tlvPadsTheLengthToTwoDigits() {
        assertThat(VietQrBuilder.tlv("54", "1000")).isEqualTo("54041000");
    }

    private static VietQrBuilder.VietQr build(String mode) {
        PaymentProperties.Sepay sepay = new PaymentProperties.Sepay(mode, "key", "0001234567890", "GENIE GIU TIEN", "MB Bank",
                "MB", "970422", 1000);
        return new VietQrBuilder(new PaymentProperties("http://localhost:8080", null, sepay)).build("TR42", 1_190_750, null);
    }

    @Test
    void liveModeReturnsAScannableBankCode() {
        assertThat(build("http").qrPayload()).startsWith("000201");
        assertThat(build("http").qrImageUrl()).startsWith("https://qr.sepay.vn/img?acc=0001234567890");
        assertThat(build("http").simulated()).isFalse();
    }

    /** Bản trưng bày: khách quét bằng app ngân hàng không được ra lệnh chuyển tiền tới số tài khoản giả. */
    @Test
    void simulatedModeNeverReturnsABankCode() {
        assertThat(build("stub").qrPayload()).isEqualTo("GENIE-DEMO-TR42");
        assertThat(build("stub").qrImageUrl()).isNull();
        assertThat(build("stub").simulated()).isTrue();
    }
}
