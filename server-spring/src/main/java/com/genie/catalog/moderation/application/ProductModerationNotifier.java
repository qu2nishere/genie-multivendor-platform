// Thông báo in-app cho shop về quyết định của sàn với sản phẩm (UC-CAT-13 bước 5, UC-CAT-11 bước 4)
package com.genie.catalog.moderation.application;

import com.genie.catalog.product.event.ProductModeratedEvent;
import com.genie.notification.inbox.application.NotificationCommand;
import com.genie.notification.inbox.application.NotificationFacade;
import com.genie.notification.inbox.application.NotificationKind;
import com.genie.notification.inbox.application.NotificationLink;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Song song với email ({@link ProductModerationMailer}, chỉ gửi khi duyệt / từ chối). Bấm vào mở form sửa sản phẩm. */
@Component
public class ProductModerationNotifier {

    private final NotificationFacade notifications;

    public ProductModerationNotifier(NotificationFacade notifications) {
        this.notifications = notifications;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onModerated(ProductModeratedEvent e) {
        String name = "\"" + e.productName() + "\"";
        String reason = ModerationDecisionService.reasonText(e.reasonCode(), e.note());
        NotificationKind type;
        String title;
        String body;
        switch (e.decision()) {
            case "APPROVED" -> {
                type = NotificationKind.PRODUCT_APPROVED;
                title = "Sản phẩm đã được duyệt";
                body = name + " đang được bán trên Genie.";
            }
            case "REJECTED" -> {
                type = NotificationKind.PRODUCT_REJECTED;
                title = "Sản phẩm chưa được duyệt";
                body = name + " bị từ chối. Lý do: " + reason + ". Sửa lại rồi gửi duyệt.";
            }
            case "LOCKED" -> {
                type = NotificationKind.SYSTEM_ALERT;
                title = "Sản phẩm bị Genie khóa";
                body = name + " đã ngừng bán. Lý do: " + reason + ". Sửa lại rồi gửi duyệt để bán tiếp.";
            }
            case "UNLOCKED" -> {
                type = NotificationKind.PRODUCT_APPROVED;
                title = "Sản phẩm đã được mở khóa";
                body = name + " đang được bán lại trên Genie.";
            }
            default -> {
                return;
            }
        }
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("event", e.decision());
        meta.put("product_id", e.productId());
        meta.put("product_name", e.productName());
        if (e.reasonCode() != null) {
            meta.put("reason_code", e.reasonCode());
        }
        notifications.sendNow(new NotificationCommand(e.vendorUserId(), type, title, body, null,
                NotificationLink.of(NotificationLink.SELLER_PRODUCT, e.productId()), meta));
    }
}
