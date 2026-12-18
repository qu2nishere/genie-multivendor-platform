package com.genie.social.review.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Chặn SĐT trong phản hồi của shop — ca biên (plan 2026-11-28 C7 R04.03, D11). */
class PhoneNumberGuardTest {

    @Test
    void blocksVietnamesePhoneNumbersInCommonFormats() {
        assertThat(PhoneNumberGuard.containsPhone("Liên hệ 0912 345 678 nhé")).isTrue();
        assertThat(PhoneNumberGuard.containsPhone("Gọi 0912345678")).isTrue();
        assertThat(PhoneNumberGuard.containsPhone("zalo:0912.345.678")).isTrue();
        assertThat(PhoneNumberGuard.containsPhone("+84.912.345.678")).isTrue();
        assertThat(PhoneNumberGuard.containsPhone("84 912 345 678")).isTrue();
        assertThat(PhoneNumberGuard.containsPhone("sdt0987-654-321")).isTrue();
        assertThat(PhoneNumberGuard.containsPhone("Hotline 028 3822 1234")).isTrue();   // cố định 02x
    }

    @Test
    void allowsOrderCodesPricesAndSpelledNumbers() {
        assertThat(PhoneNumberGuard.containsPhone("Đơn TR-20260608-000141 đã được đổi")).isFalse();
        assertThat(PhoneNumberGuard.containsPhone("Giá chỉ 1.500.000đ")).isFalse();
        assertThat(PhoneNumberGuard.containsPhone("không chín một hai ba bốn năm sáu bảy tám")).isFalse();
        assertThat(PhoneNumberGuard.containsPhone("Cảm ơn bạn đã ủng hộ shop 🧡")).isFalse();
        assertThat(PhoneNumberGuard.containsPhone("Mã vận đơn 1234567890123")).isFalse();
        assertThat(PhoneNumberGuard.containsPhone(null)).isFalse();
    }
}
