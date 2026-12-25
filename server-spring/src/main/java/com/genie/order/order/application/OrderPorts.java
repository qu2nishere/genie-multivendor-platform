// Bản mặc định của các cổng do order khai mà module khác cài (plan 2026-11-30 C5 Q10, Q11) — tiền lệ CheckoutPorts (C2)
package com.genie.order.order.application;

import com.genie.notification.admin.application.AdminInboxFacade;
import com.genie.notification.admin.application.StaffAlertKind;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Module nào cài bean cùng kiểu thì bản dưới đây không được tạo. */
@Configuration(proxyBeanMethods = false)
public class OrderPorts {

    private static final Logger log = LoggerFactory.getLogger(OrderPorts.class);

    /** Chưa có C8: báo Staff hoàn tay (sau commit), ký quỹ giữ nguyên {@code HELD}. */
    @Bean
    @ConditionalOnMissingBean(CancellationRefunds.class)
    CancellationRefunds staffAlertCancellationRefunds(AdminInboxFacade alerts) {
        return (orderId, orderCode, cause) -> {
            log.info("Đơn {} ({}) đã trả tiền online bị hủy — chờ Staff hoàn tiền tay (lý do {})", orderCode, orderId, cause);
            alerts.raise(StaffAlertKind.SYSTEM_ALERT, "Đơn " + orderCode + " cần hoàn tiền",
                    "Đơn " + orderCode + " đã thanh toán online bị hủy (" + cause + "). Hoàn tiền cho khách theo "
                            + "phương thức đã thanh toán; tiền của đơn vẫn đang được giữ.", "/admin/finance");
        };
    }

    /** Không có module payment (test riêng order) — mọi thao tác tiền phải hỏng rõ ràng. */
    @Bean
    @ConditionalOnMissingBean(OrderEscrowGateway.class)
    OrderEscrowGateway missingOrderEscrowGateway() {
        return new OrderEscrowGateway() {
            @Override
            public Optional<EscrowView> of(long orderId) {
                return Optional.empty();
            }

            @Override
            public boolean releaseNow(long orderId, OffsetDateTime now) {
                throw new IllegalStateException("Chưa có module payment cài OrderEscrowGateway — không giải ngân được");
            }

            @Override
            public void closeUnfunded(long orderId) {
                throw new IllegalStateException("Chưa có module payment cài OrderEscrowGateway — không đóng ký quỹ được");
            }

            @Override
            public void closeReturned(long orderId) {
                throw new IllegalStateException("Chưa có module payment cài OrderEscrowGateway — không đóng ký quỹ được");
            }

            @Override
            public void chargeShopShipping(long orderId, long fee) {
                throw new IllegalStateException("Chưa có module payment cài OrderEscrowGateway — không ghi phí ship được");
            }
        };
    }
}
