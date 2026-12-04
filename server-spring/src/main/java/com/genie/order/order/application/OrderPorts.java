// Bản mặc định các cổng của order/order (plan C4 H02.03) — module khác cài bean cùng kiểu thì bản này tự tắt
package com.genie.order.order.application;

import com.genie.notification.admin.application.AdminInboxFacade;
import com.genie.notification.admin.application.StaffAlertKind;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class OrderPorts {

    /** Chưa có C8: báo nhân viên "cần hoàn tiền" (ghi sau commit), Staff hoàn tay. */
    @Bean
    @ConditionalOnMissingBean(CancellationRefunds.class)
    CancellationRefunds cancellationRefunds(AdminInboxFacade staffInbox) {
        return (orderId, reason) -> staffInbox.raise(StaffAlertKind.SYSTEM_ALERT, "Đơn " + orderId + " cần hoàn tiền",
                "Lý do: " + reason, null);
    }
}
