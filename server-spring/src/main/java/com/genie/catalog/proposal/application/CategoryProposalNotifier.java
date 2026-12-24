// Thông báo in-app cho shop khi đề xuất danh mục được duyệt / từ chối (UC-CAT-17 bước 5, 5a)
package com.genie.catalog.proposal.application;

import com.genie.catalog.proposal.event.CategoryProposalReviewedEvent;
import com.genie.notification.inbox.application.NotificationCommand;
import com.genie.notification.inbox.application.NotificationFacade;
import com.genie.notification.inbox.application.NotificationKind;
import com.genie.notification.inbox.application.NotificationLink;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class CategoryProposalNotifier {

    private final NotificationFacade notifications;

    public CategoryProposalNotifier(NotificationFacade notifications) {
        this.notifications = notifications;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onReviewed(CategoryProposalReviewedEvent e) {
        String name = "\"" + e.proposedName() + "\"";
        String title = e.approved() ? "Đề xuất danh mục được duyệt" : "Đề xuất danh mục bị từ chối";
        String body = e.approved() ? "Danh mục " + name + " đã có trên Genie, bạn có thể chọn khi đăng sản phẩm."
                : "Đề xuất " + name + " không được duyệt. Lý do: " + e.reason();
        notifications.sendNow(new NotificationCommand(e.vendorUserId(), NotificationKind.SYSTEM_ALERT, title, body, null,
                NotificationLink.of(NotificationLink.SELLER_CATALOG),
                Map.of("event", e.approved() ? "CATEGORY_PROPOSAL_APPROVED" : "CATEGORY_PROPOSAL_REJECTED",
                        "proposal_id", e.proposalId(), "proposed_name", e.proposedName())));
    }
}
