package com.genie.social.chat.application;

import com.genie.auth.profile.application.AccountCounterContributor;
import com.genie.social.chat.domain.Conversation.Side;
import java.util.Map;
import org.springframework.stereotype.Component;

/** {@code GET /me} → {@code counters.unread_chats}: tin chưa đọc phía người mua (phía shop có huy hiệu riêng ở Kênh Người Bán). */
@Component
class UnreadChatCounter implements AccountCounterContributor {

    private final ChatQueryService chats;

    UnreadChatCounter(ChatQueryService chats) {
        this.chats = chats;
    }

    @Override
    public Map<String, Long> countersOf(long userId) {
        return Map.of("unread_chats", chats.unreadTotal(userId, Side.CUSTOMER));
    }
}
