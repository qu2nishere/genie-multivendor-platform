// Báo shop tiền đã về ví sau giải ngân (UC-PAY-07 b3, UC-NOT-01; plan C3 D17, E07.01)
package com.genie.payment.escrow.application;

import com.genie.notification.inbox.application.NotificationCommand;
import com.genie.notification.inbox.application.NotificationFacade;
import com.genie.notification.inbox.application.NotificationKind;
import com.genie.notification.inbox.application.NotificationLink;
import com.genie.payment.event.EscrowReleasedEvent;
import java.text.NumberFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class EscrowReleaseNotificationListener {

    private final NotificationFacade notifications;

    public EscrowReleaseNotificationListener(NotificationFacade notifications) {
        this.notifications = notifications;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onReleased(EscrowReleasedEvent e) {
        if (e.netAmount() == null || e.netAmount().signum() <= 0) {
            return;
        }
        String money = NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN")).format(e.netAmount()) + "₫";
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("event", "WALLET_CREDITED");
        meta.put("order_code", e.orderCode());
        meta.put("amount", e.netAmount().longValue());
        if (e.balanceAfter() != null) {
            meta.put("balance_after", e.balanceAfter().longValue());
        }
        notifications.sendNow(new NotificationCommand(e.vendorUserId(), NotificationKind.WALLET_CREDITED,
                "Tiền đã về ví shop", "Đơn " + e.orderCode() + " đã hoàn tất, " + money + " đã vào ví của shop.", null,
                NotificationLink.of(NotificationLink.ORDER, e.orderId()), meta));
    }
}
