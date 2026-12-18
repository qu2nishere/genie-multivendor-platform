// Email "thanh toán chưa thành công" cho khách (UC-PAY-03 b7, UC-NOT-03; plan 2026-12-06 C11 D7, D8, J05.02)
package com.genie.payment.vnpay.application;

import com.genie.common.mail.MailFormat;
import com.genie.common.mail.MailTemplate;
import com.genie.notification.email.application.MailCommand;
import com.genie.notification.email.application.TransactionalMailer;
import com.genie.order.checkout.application.OrderPaymentFacade;
import com.genie.payment.event.PaymentFailedEvent;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Nghe đồng bộ trong transaction IPN (C11 D8): xếp {@code PAYMENT_FAILED} vào outbox — số tiền + hạn giữ hàng đọc từ phiên.
 * Thư thành công (hóa đơn điện tử) do {@code order} gửi khi đơn {@code PAID} ({@code OrderMailListener}). Cùng phiên
 * thất bại liên tiếp trong 10 phút chỉ một thư (D10).
 */
@Component
public class PaymentMailListener {

    private static final Logger log = LoggerFactory.getLogger(PaymentMailListener.class);

    private final TransactionalMailer mailer;
    private final OrderPaymentFacade orders;
    private final String webUrl;

    public PaymentMailListener(TransactionalMailer mailer, OrderPaymentFacade orders,
                               @Value("${genie.web-url:http://localhost:4321}") String webUrl) {
        this.mailer = mailer;
        this.orders = orders;
        this.webUrl = webUrl;
    }

    @EventListener
    public void onFailed(PaymentFailedEvent e) {
        if (e.userId() <= 0) {
            return;
        }
        try {
            Map<String, Object> vars = new LinkedHashMap<>();
            vars.put("code", e.paymentCode());
            vars.put("method", e.method());
            orders.session(e.sessionId()).ifPresent(s -> {
                vars.put("amount", MailFormat.vnd(s.totalAmount()));
                vars.put("holdUntil", s.awaitingPayment() ? MailFormat.dateTime(s.expiresAt()) : "");
            });
            vars.putIfAbsent("amount", "");
            vars.putIfAbsent("holdUntil", "");
            vars.put("retryUrl", webUrl + "/checkout/result?session=" + e.sessionId());
            mailer.queue(MailCommand.of(e.userId(), MailTemplate.PAYMENT_FAILED, vars, "CHECKOUT_SESSION", e.sessionId()));
        } catch (RuntimeException ex) {
            log.warn("Không xếp được email PAYMENT_FAILED phiên {}: {}", e.sessionId(), ex.toString());
        }
    }
}
