// Định dạng tiền / ngày / số tài khoản trong email (plan 2026-12-06 C11 G11, N5)
package com.genie.common.mail;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

class MailFormatTest {

    @Test
    void formatsVndLikeTheWeb() {
        assertThat(MailFormat.vnd(0)).isEqualTo("0 ₫");
        assertThat(MailFormat.vnd(999)).isEqualTo("999 ₫");
        assertThat(MailFormat.vnd(1_190_750)).isEqualTo("1.190.750 ₫");
        assertThat(MailFormat.vnd(-35_500)).isEqualTo("-35.500 ₫");
        assertThat(MailFormat.vnd(new BigDecimal("15000.00"))).isEqualTo("15.000 ₫");
    }

    @Test
    void showsVietnamTime() {
        assertThat(MailFormat.dateTime(OffsetDateTime.parse("2026-12-06T02:30:00Z"))).isEqualTo("09:30 06/12/2026");
        assertThat(MailFormat.dateTime(null)).isEmpty();
    }

    @Test
    void masksAccountAndEmail() {
        assertThat(MailFormat.maskAccount("0123456789")).isEqualTo("0123 •••• 789");
        assertThat(MailFormat.maskAccount("12345")).isEqualTo("•••• 345");
        assertThat(MailFormat.maskAccount(" ")).isEmpty();
        assertThat(MailFormat.maskEmail("nguyenvana@gmail.com")).isEqualTo("n***@gmail.com");
    }
}
