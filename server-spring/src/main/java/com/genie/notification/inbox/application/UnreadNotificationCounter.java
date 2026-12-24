package com.genie.notification.inbox.application;

import com.genie.auth.profile.application.AccountCounterContributor;
import java.util.Map;
import org.springframework.stereotype.Component;

/** {@code GET /me} → {@code counters.unread_notifications}: cùng số với {@code summary.unread_count} của hộp thư. */
@Component
class UnreadNotificationCounter implements AccountCounterContributor {

    private final InboxReadModel inbox;

    UnreadNotificationCounter(InboxReadModel inbox) {
        this.inbox = inbox;
    }

    @Override
    public Map<String, Long> countersOf(long userId) {
        return Map.of("unread_notifications", inbox.viewer(userId).map(inbox::unreadCount).orElse(0L));
    }
}
