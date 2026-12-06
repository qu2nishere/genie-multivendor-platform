// Lịch gửi lại email lỗi (UC-NOT-03 b5; API 12.2 "tối đa 3 lần"; plan 2026-12-06 C11 D5)
package com.genie.notification.email.application;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Lần gửi đầu ngay sau commit; lỗi lần thứ {@code n} → chờ {@code delays[n-1]} rồi gửi lại. Mặc định 1 / 5 / 25 phút =
 * <b>3 lần gửi lại</b>; lỗi lần thứ 4 → hết lượt ({@code FAILED} vĩnh viễn). {@code lease} = thời gian "thuê" một dòng
 * đang gửi — quá hạn mà chưa ghi kết quả (tắt máy giữa chừng) thì job nhặt lại.
 */
@Component
public class MailBackoff {

    private final List<Duration> delays;
    private final Duration lease;

    public MailBackoff(@Value("${genie.mail.retry-delays:PT1M,PT5M,PT25M}") List<Duration> delays,
                       @Value("${genie.mail.lease:PT2M}") Duration lease) {
        if (delays.isEmpty()) {
            throw new IllegalArgumentException("genie.mail.retry-delays phải có ít nhất một mốc");
        }
        this.delays = List.copyOf(delays);
        this.lease = lease;
    }

    /** Số lần gửi lại tối đa. */
    public int maxRetries() {
        return delays.size();
    }

    /**
     * Lần gửi kế tiếp sau khi lỗi lần thứ {@code failures} (1 = lần gửi đầu lỗi); {@code null} = hết lượt.
     */
    public OffsetDateTime nextAttempt(int failures, OffsetDateTime now) {
        if (failures < 1 || failures > delays.size()) {
            return null;
        }
        return now.plus(delays.get(failures - 1));
    }

    public OffsetDateTime leaseUntil(OffsetDateTime now) {
        return now.plus(lease);
    }
}
