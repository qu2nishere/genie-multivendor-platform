// Thông báo sau thanh toán online (UC-LOG-01 b1, UC-NOT-01; plan C3 D17, E05.06)
package com.genie.payment.vnpay.application;

import com.genie.common.realtime.UserChannel;
import com.genie.notification.inbox.application.NotificationCommand;
import com.genie.notification.inbox.application.NotificationFacade;
import com.genie.notification.inbox.application.NotificationKind;
import com.genie.notification.inbox.application.NotificationLink;
import com.genie.payment.event.PaymentFailedEvent;
import com.genie.payment.event.PaymentSucceededEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sau commit: người mua {@code PAYMENT_SUCCESS} / {@code PAYMENT_FAILED}, từng shop {@code NEW_ORDER_FOR_VENDOR} (đơn online
 * chỉ báo shop khi đã trả tiền — COD báo lúc đặt ở {@code CheckoutNotificationListener}); đẩy {@code /user/queue/payments}
 * để màn VietQR / trang kết quả tự chuyển (web vẫn hỏi lại mỗi 3 giây phòng mất kết nối).
 */
@Component
public class PaymentNotificationListener {

    private final NotificationFacade notifications;
    private final UserChannel channel;

    public PaymentNotificationListener(NotificationFacade notifications, UserChannel channel) {
        this.notifications = notifications;
        this.channel = channel;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onSucceeded(PaymentSucceededEvent e) {
        List<String> codes = e.orders().stream().map(PaymentSucceededEvent.PaidOrder::orderCode).toList();
        List<NotificationCommand> cmds = new ArrayList<>();
        String body = codes.size() == 1 ? "Đơn " + codes.get(0) + " đã được thanh toán. Shop sẽ xác nhận sớm."
                : codes.size() + " đơn " + String.join(", ", codes) + " đã được thanh toán. Các shop sẽ xác nhận sớm.";
        cmds.add(new NotificationCommand(e.userId(), NotificationKind.PAYMENT_SUCCESS, "Thanh toán thành công", body, null,
                NotificationLink.of(NotificationLink.ORDER, e.orders().isEmpty() ? null : e.orders().get(0).orderId()),
                Map.of("event", "PAYMENT_SUCCESS", "order_codes", codes, "payment_method", e.method(),
                        "payment_code", e.paymentCode())));
        for (PaymentSucceededEvent.PaidOrder o : e.orders()) {
            cmds.add(new NotificationCommand(o.vendorUserId(), NotificationKind.NEW_ORDER_FOR_VENDOR,
                    "Đơn hàng mới " + o.orderCode(), "Đơn đã thanh toán " + e.method() + " — vui lòng xác nhận trong 24 giờ.",
                    null, NotificationLink.of(NotificationLink.ORDER, o.orderId()),
                    Map.of("event", "NEW_ORDER", "order_code", o.orderCode())));
        }
        notifications.sendManyNow(cmds);
        channel.sendNow(e.userId(), UserChannel.PAYMENTS, payload(e.sessionId(), "COMPLETED", "SUCCESS"));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onFailed(PaymentFailedEvent e) {
        if (e.userId() <= 0) {
            return;
        }
        notifications.sendNow(new NotificationCommand(e.userId(), NotificationKind.PAYMENT_FAILED,
                "Thanh toán chưa thành công",
                "Giao dịch " + e.paymentCode() + " chưa thành công. Hàng vẫn được giữ tới hết hạn — bạn có thể thanh toán lại.",
                null, NotificationLink.of(NotificationLink.ORDER),
                Map.of("event", "PAYMENT_FAILED", "checkout_session_id", e.sessionId(), "gateway_code",
                        e.gatewayCode() == null ? "" : e.gatewayCode())));
        channel.sendNow(e.userId(), UserChannel.PAYMENTS, payload(e.sessionId(), "PAYMENT_PENDING", "FAILED"));
    }

    private static Map<String, Object> payload(long sessionId, String status, String paymentStatus) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("checkout_session_id", sessionId);
        m.put("status", status);
        m.put("payment_status", paymentStatus);
        return m;
    }
}
