// Shop bị đình chỉ → báo khách có đơn chưa bàn giao (UC-ADM-03; plan 2026-12-24 SL01.06)
package com.genie.order.order.application;

import com.genie.auth.profile.event.AccountSuspendedEvent;
import com.genie.notification.inbox.application.NotificationCommand;
import com.genie.notification.inbox.application.NotificationFacade;
import com.genie.notification.inbox.application.NotificationKind;
import com.genie.notification.inbox.application.NotificationLink;
import com.genie.order.order.application.OpenOrders.WaitingOrder;
import com.genie.vendor.shop.application.ShopFacade;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Đơn không bị hủy theo: shop có thể được mở khóa lại. Khách được báo để tự chọn chờ hoặc hủy và nhận lại tiền (UC-ORD-10).
 * Mỗi đơn báo tối đa một lần trong 24 giờ, kể cả khi shop bị khóa — mở — khóa lại.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ShopSuspendedListener {

    static final int BATCH = 200;
    static final Duration ONCE_PER = Duration.ofHours(24);

    private final OpenOrders openOrders;
    private final ShopFacade shops;
    private final NotificationFacade notifications;
    private final StringRedisTemplate redis;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onSuspended(AccountSuspendedEvent e) {
        ShopFacade.ShopView shop = shops.findByVendorUserId(e.userId()).orElse(null);
        if (shop == null) {
            return;   // người mua bình thường, không có shop
        }
        long after = 0;
        List<WaitingOrder> page;
        do {
            page = openOrders.awaitingHandoverPage(e.userId(), after, BATCH);
            for (WaitingOrder o : page) {
                after = o.id();
                tell(shop, o);
            }
        } while (page.size() == BATCH);
    }

    private void tell(ShopFacade.ShopView shop, WaitingOrder o) {
        try {
            if (Boolean.FALSE.equals(redis.opsForValue().setIfAbsent("order:shop-suspended:" + o.id(), "1", ONCE_PER))) {
                return;
            }
        } catch (RuntimeException ex) {
            log.warn("Redis lỗi khi chống báo trùng đơn {} — vẫn gửi: {}", o.id(), ex.toString());
        }
        try {
            notifications.sendNow(new NotificationCommand(o.customerId(), NotificationKind.ORDER_STATUS_CHANGED,
                    "Shop " + shop.name() + " tạm ngừng hoạt động",
                    "Đơn " + o.code() + " có thể giao chậm. Bạn có thể chờ, hoặc hủy đơn để nhận lại tiền đã trả.", null,
                    NotificationLink.of(NotificationLink.ORDER, o.id()),
                    Map.of("event", "SHOP_SUSPENDED", "order_code", o.code(), "shop_name", shop.name())));
        } catch (RuntimeException ex) {
            log.warn("Không báo được khách về đơn {}: {}", o.id(), ex.toString());
        }
    }
}
