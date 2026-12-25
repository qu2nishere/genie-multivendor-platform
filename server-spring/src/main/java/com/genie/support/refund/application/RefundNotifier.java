// Thông báo trong app + sự kiện công khai của chuỗi trả hàng (UC-SUP-01 b8, UC-SUP-04 b3; plan C8 D20, U04.04)
package com.genie.support.refund.application;

import com.genie.notification.admin.application.AdminInboxFacade;
import com.genie.notification.admin.application.StaffAlertKind;
import com.genie.notification.inbox.application.NotificationCommand;
import com.genie.notification.inbox.application.NotificationFacade;
import com.genie.notification.inbox.application.NotificationKind;
import com.genie.notification.inbox.application.NotificationLink;
import com.genie.order.order.application.OrderRefundFacade;
import com.genie.support.refund.domain.RefundRequest;
import com.genie.support.refund.event.DisputeResolvedEvent;
import com.genie.support.refund.event.RefundCompletedEvent;
import com.genie.support.refund.event.RefundRequestOpenedEvent;
import com.genie.support.refund.event.RefundRequestUpdatedEvent;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * {@link NotificationFacade#send} chỉ gửi sau commit; sự kiện công khai phát trong transaction (người nghe tự chọn
 * {@code AFTER_COMMIT} — C11 J07).
 */
@Component
public class RefundNotifier {

    private final NotificationFacade notifications;
    private final AdminInboxFacade staff;
    private final ApplicationEventPublisher events;

    public RefundNotifier(NotificationFacade notifications, AdminInboxFacade staff, ApplicationEventPublisher events) {
        this.notifications = notifications;
        this.staff = staff;
        this.events = events;
    }

    public void opened(RefundRequest r, OrderRefundFacade.Snapshot o) {
        send(o.vendorUserId(), NotificationKind.ORDER_STATUS_CHANGED, "Yêu cầu trả hàng mới — hạn 48 giờ",
                "Đơn " + o.code() + " có yêu cầu " + r.displayCode() + ". Phản hồi trước khi hết 48 giờ, quá hạn hệ thống "
                        + "tự đồng ý.", o.id(), "REFUND_REQUEST_NEW", r);
        events.publishEvent(new RefundRequestOpenedEvent(r.getId(), r.displayCode(), o.id(), o.code(), o.customerId(),
                o.vendorUserId(), money(r), r.getShopResponseDueAt()));
    }

    /** Shop / cron đổi bước — báo khách. */
    public void updated(RefundRequest r, OrderRefundFacade.Snapshot o, String action, String title, String body) {
        send(o.customerId(), NotificationKind.ORDER_STATUS_CHANGED, title, body, o.id(), "REFUND_" + action, r);
        events.publishEvent(new RefundRequestUpdatedEvent(r.getId(), r.displayCode(), o.id(), o.code(), o.customerId(),
                o.vendorUserId(), action, r.getStatus().name(), body));
    }

    /** Khách đổi bước (bổ sung bằng chứng / khiếu nại) — báo shop. */
    public void toShop(RefundRequest r, OrderRefundFacade.Snapshot o, String title, String body) {
        send(o.vendorUserId(), NotificationKind.ORDER_STATUS_CHANGED, title, body, o.id(), "REFUND_UPDATE", r);
    }

    public void disputeOpened(RefundRequest r, OrderRefundFacade.Snapshot o) {
        staff.raise(StaffAlertKind.SYSTEM_ALERT, "Tranh chấp trả hàng mới " + r.displayCode(),
                "Đơn " + o.code() + " cần sàn phân xử.", "/admin/refunds");
    }

    public void resolved(RefundRequest r, OrderRefundFacade.Snapshot o, String outcome, String verdict) {
        String body = "Kết quả phân xử yêu cầu " + r.displayCode() + ": " + outcomeLabel(outcome) + ".";
        send(o.customerId(), NotificationKind.ORDER_STATUS_CHANGED, "Genie đã phân xử yêu cầu trả hàng", body, o.id(),
                "DISPUTE_RESULT", r);
        send(o.vendorUserId(), NotificationKind.ORDER_STATUS_CHANGED, "Genie đã phân xử yêu cầu trả hàng", body, o.id(),
                "DISPUTE_RESULT", r);
        events.publishEvent(new DisputeResolvedEvent(r.getId(), r.displayCode(), o.id(), o.code(), o.customerId(),
                o.vendorUserId(), outcome, verdict));
    }

    public void refunded(RefundRequest r, OrderRefundFacade.Snapshot o, int coins, String method, String transactionRef,
                         java.time.OffsetDateTime at, long vendorCharge) {
        String body = money(r) == 0 ? "Đã hoàn " + coins + " Điểm Genie cho đơn " + o.code() + "."
                : "Đã hoàn " + vnd(money(r)) + " cho đơn " + o.code()
                + (coins > 0 ? " và " + coins + " Điểm Genie" : "") + ". Tiền về tài khoản trong 1–7 ngày làm việc.";
        send(o.customerId(), NotificationKind.REFUND_PROCESSED, "Đã hoàn tiền", body, o.id(), "REFUND_COMPLETED", r);
        if (!r.isSystemGenerated()) {
            send(o.vendorUserId(), NotificationKind.ORDER_STATUS_CHANGED, "Yêu cầu trả hàng đã hoàn tiền",
                    "Yêu cầu " + r.displayCode() + " của đơn " + o.code() + " đã hoàn tiền cho khách."
                            + (vendorCharge > 0 ? " Shop chịu " + vnd(vendorCharge) + " phí vận chuyển của lần trả hàng này." : ""),
                    o.id(),
                    "REFUND_COMPLETED", r);
        }
        events.publishEvent(new RefundCompletedEvent(r.getId(), r.displayCode(), o.id(), o.code(), o.customerId(),
                money(r), coins, method, transactionRef, at));
    }

    public void staffAlert(String title, String body) {
        staff.raise(StaffAlertKind.SYSTEM_ALERT, title, body, "/admin/refunds");
    }

    private void send(long userId, NotificationKind kind, String title, String body, long orderId, String event,
                      RefundRequest r) {
        notifications.send(new NotificationCommand(userId, kind, title, body, null,
                NotificationLink.of(NotificationLink.ORDER, orderId),
                Map.of("event", event, "refund_request_id", r.getId(), "refund_code", r.displayCode(),
                        "status", r.getStatus().name())));
    }

    static String outcomeLabel(String outcome) {
        return switch (outcome) {
            case "REFUND_NOW" -> "người mua đúng — hoàn tiền ngay";
            case "RETURN_THEN_REFUND" -> "người mua đúng — gửi trả hàng rồi hoàn tiền";
            case "DENY" -> "người bán đúng — bác yêu cầu";
            case "CARRIER_FAULT" -> "lỗi vận chuyển, Genie hoàn tiền cho khách";
            default -> outcome;
        };
    }

    private static String vnd(long amount) {
        return String.format("%,d", amount).replace(',', '.') + "đ";
    }

    static long money(RefundRequest r) {
        return r.getRefundAmount().longValue();
    }

    static OffsetDateTime plus48h(OffsetDateTime t) {
        return t == null ? null : t.plusHours(48);
    }
}
