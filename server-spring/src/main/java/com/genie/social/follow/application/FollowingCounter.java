package com.genie.social.follow.application;

import com.genie.auth.profile.application.AccountCounterContributor;
import java.util.Map;
import org.springframework.stereotype.Component;

/** {@code GET /me} → {@code counters.following_shops}: chỉ shop còn hiển thị, cùng số với {@code summary.total} của trang theo dõi. */
@Component
class FollowingCounter implements AccountCounterContributor {

    private final ShopFollowQueryService follows;

    FollowingCounter(ShopFollowQueryService follows) {
        this.follows = follows;
    }

    @Override
    public Map<String, Long> countersOf(long userId) {
        return Map.of("following_shops", follows.total(userId));
    }
}
