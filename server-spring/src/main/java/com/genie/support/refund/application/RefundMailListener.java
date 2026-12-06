// Email chuỗi trả hàng / hoàn tiền: yêu cầu mới (shop), cập nhật (khách), phân xử (hai bên), đã hoàn tiền (khách)
// (UC-SUP-01…04, UC-NOT-03; plan 2026-12-06 C11 D7, D8, J07)
package com.genie.support.refund.application;

import com.genie.common.mail.MailFormat;
import com.genie.common.mail.MailTemplate;
import com.genie.notification.email.application.MailCommand;
import com.genie.notification.email.application.TransactionalMailer;
import com.genie.support.refund.event.DisputeResolvedEvent;
import com.genie.support.refund.event.RefundCompletedEvent;
import com.genie.support.refund.event.RefundRequestOpenedEvent;
import com.genie.support.refund.event.RefundRequestUpdatedEvent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Nghe <b>đồng bộ</b> 4 sự kiện công khai của {@link RefundNotifier} (phát trong transaction nghiệp vụ) và xếp email vào
 * outbox — rollback thì không có thư (C11 N1, D8). Khách xem yêu cầu ở trang đơn {@code /orders/{id}}, shop ở
 * {@code /seller/returns}. Cập nhật yêu cầu lặp được nên đối tượng chống trùng gồm cả bước ({@code id:action}).
 */
@Component
public class RefundMailListener {

    private static final Logger log = LoggerFactory.getLogger(RefundMailListener.class);
    private static final String REF = "REFUND_REQUEST";

    private final TransactionalMailer mailer;
    private final NamedParameterJdbcTemplate jdbc;
    private final String webUrl;

    public RefundMailListener(TransactionalMailer mailer, NamedParameterJdbcTemplate jdbc,
                              @Value("${genie.web-url:http://localhost:4321}") String webUrl) {
        this.mailer = mailer;
        this.jdbc = jdbc;
        this.webUrl = webUrl;
    }

    @EventListener
    public void onOpened(RefundRequestOpenedEvent e) {
        safely("REFUND_REQUEST_NEW " + e.code(), () -> {
            Map<String, Object> vars = new LinkedHashMap<>();
            vars.put("storeName", storeName(e.vendorUserId()));
            vars.put("code", e.code());
            vars.put("orderCode", e.orderCode());
            vars.put("amount", MailFormat.vnd(e.amount()));
            vars.put("deadline", MailFormat.dateTime(e.shopDeadlineAt()));
            vars.put("requestUrl", webUrl + "/seller/returns");
            mailer.queue(MailCommand.of(e.vendorUserId(), MailTemplate.REFUND_REQUEST_NEW, vars, REF, e.refundRequestId()));
        });
    }

    @EventListener
    public void onUpdated(RefundRequestUpdatedEvent e) {
        safely("REFUND_REQUEST_UPDATE " + e.code(), () -> {
            Map<String, Object> vars = new LinkedHashMap<>();
            vars.put("code", e.code());
            vars.put("orderCode", e.orderCode());
            vars.put("action", e.action());
            vars.put("message", e.message() == null ? "" : e.message());
            vars.put("requestUrl", webUrl + "/orders/" + e.orderId());
            mailer.queue(MailCommand.of(e.customerId(), MailTemplate.REFUND_REQUEST_UPDATE, vars, REF,
                    e.refundRequestId() + ":" + e.action()));
        });
    }

    @EventListener
    public void onDisputeResolved(DisputeResolvedEvent e) {
        safely("DISPUTE_RESULT " + e.code(), () -> {
            for (boolean forShop : List.of(false, true)) {
                Map<String, Object> vars = new LinkedHashMap<>();
                vars.put("code", e.code());
                vars.put("orderCode", e.orderCode());
                vars.put("outcome", e.outcome());
                vars.put("verdict", e.verdict() == null ? "" : e.verdict());
                vars.put("forShop", forShop);
                vars.put("requestUrl", forShop ? webUrl + "/seller/returns" : webUrl + "/orders/" + e.orderId());
                mailer.queue(MailCommand.of(forShop ? e.vendorUserId() : e.customerId(), MailTemplate.DISPUTE_RESULT,
                        vars, REF, e.refundRequestId() + ":" + e.outcome()));
            }
        });
    }

    @EventListener
    public void onRefunded(RefundCompletedEvent e) {
        safely("REFUND_COMPLETED " + e.code(), () -> {
            Map<String, Object> vars = new LinkedHashMap<>();
            vars.put("code", e.code());
            vars.put("orderCode", e.orderCode());
            vars.put("amount", MailFormat.vnd(e.amount()));
            vars.put("coins", e.coins() > 0 ? String.format("%,d", e.coins()).replace(',', '.') : "");
            vars.put("method", e.method());
            vars.put("transactionRef", e.transactionRef() == null ? "" : e.transactionRef());
            vars.put("refundedAt", MailFormat.dateTime(e.at()));
            vars.put("requestUrl", webUrl + "/orders/" + e.orderId());
            mailer.queue(MailCommand.of(e.customerId(), MailTemplate.REFUND_COMPLETED, vars, REF, e.refundRequestId()));
        });
    }

    private String storeName(long vendorUserId) {
        return jdbc.query("SELECT shop_name FROM vendor_profiles WHERE user_id = :uid",
                new MapSqlParameterSource("uid", vendorUserId), (rs, i) -> rs.getString(1))
                .stream().findFirst().orElse("");
    }

    private static void safely(String what, Runnable task) {
        try {
            task.run();
        } catch (RuntimeException ex) {
            log.warn("Không xếp được email {}: {}", what, ex.toString());
        }
    }
}
