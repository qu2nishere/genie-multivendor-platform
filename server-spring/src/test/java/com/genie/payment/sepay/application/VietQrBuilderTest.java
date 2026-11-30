package com.genie.payment.sepay.application;

import static org.assertj.core.api.Assertions.assertThat;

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
}
