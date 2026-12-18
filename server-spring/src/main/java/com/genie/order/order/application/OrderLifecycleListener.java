// Thông báo sau khi đơn đổi trạng thái do người mua / tự động (UC-ORD-10 b6, UC-ORD-12; plan 2026-11-30 C5 Q18)
package com.genie.order.order.application;

import com.genie.notification.inbox.application.NotificationCommand;
import com.genie.notification.inbox.application.NotificationFacade;
import com.genie.notification.inbox.application.NotificationKind;
import com.genie.notification.inbox.application.NotificationLink;
import com.genie.order.order.event.OrderCompletedEvent;
import com.genie.order.order.event.OrderStatusChangedEvent;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Chỉ phần của C5 — khách hủy (báo shop), tự hoàn tất (báo khách "đánh giá ngay"). Giải ngân báo shop là việc của C3
 * ({@code WALLET_CREDITED}). C4 thêm thông báo cho bước của shop / hãng ở listener riêng.
 */
@Component
public class OrderLifecycleListener {

    static final Map<String, String> REASON_LABELS = Map.of(
            "CHANGE_OF_MIND", "Đổi ý",
            "CHANGE_ADDRESS", "Muốn đổi địa chỉ",
            "CHANGE_VARIANT", "Muốn đổi sản phẩm / phân loại",
            "FOUND_BETTER_PRICE", "Tìm được giá tốt hơn",
            "OTHER", "Lý do khác");

    private final NotificationFacade notifications;

    public OrderLifecycleListener(NotificationFacade notifications) {
        this.notifications = notifications;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onStatusChanged(OrderStatusChangedEvent e) {
        if (!"CANCELLED".equals(e.to()) || !"CUSTOMER".equals(e.actor())) {
            return;
        }
        String label = REASON_LABELS.getOrDefault(e.reason(), e.reason());
        notifications.sendNow(new NotificationCommand(e.vendorUserId(), NotificationKind.ORDER_STATUS_CHANGED,
                "Khách đã hủy đơn " + e.orderCode(), "Lý do: " + label + ".", null,
                NotificationLink.of(NotificationLink.ORDER, e.orderId()),
                Map.of("event", "ORDER_CANCELLED_BY_CUSTOMER", "order_code", e.orderCode(), "reason_code",
                        e.reason() == null ? "" : e.reason())));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCompleted(OrderCompletedEvent e) {
        if (!OrderLifecycleService.AUTO_COMPLETE.equals(e.trigger())
                && !OrderLifecycleService.COD_REMITTED.equals(e.trigger())) {
            return;   // khách tự bấm "Đã nhận hàng" thì đã thấy kết quả ngay trên màn hình
        }
        notifications.sendNow(new NotificationCommand(e.customerId(), NotificationKind.ORDER_STATUS_CHANGED,
                "Đơn " + e.orderCode() + " đã hoàn tất", "Cảm ơn bạn đã mua hàng — hãy đánh giá sản phẩm để nhận Điểm Genie.",
                null, NotificationLink.of(NotificationLink.ORDER, e.orderId()),
                Map.of("event", "ORDER_COMPLETED", "order_code", e.orderCode(), "trigger", e.trigger())));
    }
}
