// Báo khách khi shop phản hồi đánh giá (UC-SOC-04 b6; plan 2026-11-28 C7 R04.02, D11) — sau commit, không chặn luồng phản hồi
package com.genie.social.review.application;

import com.genie.notification.inbox.application.NotificationCommand;
import com.genie.notification.inbox.application.NotificationFacade;
import com.genie.notification.inbox.application.NotificationKind;
import com.genie.notification.inbox.application.NotificationLink;
import com.genie.social.review.event.ReviewRepliedEvent;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Thông báo {@code REVIEW_REPLIED}: "Người bán [Tên Shop] vừa phản hồi đánh giá của bạn", bấm vào → trang sản phẩm. */
@Component
public class ReviewReplyNotifier {

    private static final Logger log = LoggerFactory.getLogger(ReviewReplyNotifier.class);

    private final NotificationFacade notifications;
    private final JdbcTemplate jdbc;

    public ReviewReplyNotifier(NotificationFacade notifications, JdbcTemplate jdbc) {
        this.notifications = notifications;
        this.jdbc = jdbc;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onReplied(ReviewRepliedEvent e) {
        try {
            String shop = jdbc.queryForList("SELECT shop_name FROM vendor_profiles WHERE user_id = ?", String.class,
                    e.vendorUserId()).stream().findFirst().orElse("Shop");
            notifications.sendNow(new NotificationCommand(e.customerId(), NotificationKind.REVIEW_REPLIED,
                    "Shop đã phản hồi đánh giá", "Người bán " + shop + " vừa phản hồi đánh giá của bạn", null,
                    NotificationLink.of(NotificationLink.PRODUCT, e.productId()),
                    Map.of("review_id", e.reviewId(), "product_id", e.productId(), "shop_name", shop)));
        } catch (RuntimeException ex) {
            log.warn("Không gửi được thông báo phản hồi đánh giá {}: {}", e.reviewId(), ex.getMessage());
        }
    }
}
