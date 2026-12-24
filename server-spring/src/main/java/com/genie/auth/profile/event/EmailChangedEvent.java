package com.genie.auth.profile.event;

import com.genie.common.security.ClientInfo;
import java.time.OffsetDateTime;

/**
 * Email đăng nhập vừa đổi (UC-AUTH-08) — báo về email cũ, chuyển thư đang chờ gửi sang email mới.
 * {@code ipAddress}, {@code userAgent} của request thực hiện, có thể {@code null}.
 */
public record EmailChangedEvent(Long userId, String oldEmail, String newEmail, OffsetDateTime changedAt,
                                String ipAddress, String userAgent) {

    public static EmailChangedEvent of(Long userId, String oldEmail, String newEmail, OffsetDateTime changedAt,
                                       ClientInfo client) {
        return new EmailChangedEvent(userId, oldEmail, newEmail, changedAt,
                client == null ? null : client.ip(), client == null ? null : client.userAgent());
    }
}
