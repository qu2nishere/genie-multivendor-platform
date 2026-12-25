package com.genie.admin.users.application;

import com.genie.social.review.application.HiddenReviewFacade;
import java.util.Collection;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Cột "Cảnh báo", phần của khách: số đánh giá bị nhân viên ẩn. Cài ngay trong {@code admin} vì {@code social} mà phụ thuộc
 * {@code admin} thì tạo vòng.
 */
@Component
class HiddenReviewStats implements UserWarningStats {

    private final HiddenReviewFacade reviews;

    HiddenReviewStats(HiddenReviewFacade reviews) {
        this.reviews = reviews;
    }

    @Override
    public Map<Long, Integer> warningCounts(Collection<Long> userIds) {
        return reviews.hiddenCounts(userIds);
    }
}
