// Lịch gửi lại email lỗi: 1 / 5 / 25 phút rồi dừng (UC-NOT-03 b5; plan 2026-12-06 C11 D5)
package com.genie.notification.email;

import static org.assertj.core.api.Assertions.assertThat;

import com.genie.notification.email.application.MailBackoff;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class MailBackoffTest {

    private final MailBackoff backoff = new MailBackoff(
            List.of(Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(25)), Duration.ofMinutes(2));
    private final OffsetDateTime now = OffsetDateTime.parse("2026-12-06T02:00:00Z");

    @Test
    void retriesThreeTimesThenStops() {
        assertThat(backoff.maxRetries()).isEqualTo(3);
        assertThat(backoff.nextAttempt(1, now)).isEqualTo(now.plusMinutes(1));
        assertThat(backoff.nextAttempt(2, now)).isEqualTo(now.plusMinutes(5));
        assertThat(backoff.nextAttempt(3, now)).isEqualTo(now.plusMinutes(25));
        assertThat(backoff.nextAttempt(4, now)).isNull();
        assertThat(backoff.nextAttempt(0, now)).isNull();
    }

    @Test
    void leaseLastsTwoMinutes() {
        assertThat(backoff.leaseUntil(now)).isEqualTo(now.plusMinutes(2));
    }
}
