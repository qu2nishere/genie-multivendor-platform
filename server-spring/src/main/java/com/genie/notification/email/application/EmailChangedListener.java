package com.genie.notification.email.application;

import com.genie.auth.profile.event.EmailChangedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Người dùng đổi email đăng nhập (UC-AUTH-08): thư đang chờ gửi đã chụp địa chỉ cũ lúc xếp hàng, phải chuyển sang địa
 * chỉ mới. Chạy trong cùng transaction với việc đổi email.
 */
@Component
class EmailChangedListener {

    private final MailOutbox outbox;

    EmailChangedListener(MailOutbox outbox) {
        this.outbox = outbox;
    }

    @EventListener
    public void onEmailChanged(EmailChangedEvent event) {
        outbox.redirectWaiting(event.userId(), event.newEmail());
    }
}
