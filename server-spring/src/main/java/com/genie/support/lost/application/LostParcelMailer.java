// Email báo shop khi kiện được xác nhận thất lạc (UC-LOG-03, UC-NOT-03; policy 10.6; plan quét toàn diện N08.03)
package com.genie.support.lost.application;

import com.genie.common.mail.MailFormat;
import com.genie.common.mail.MailTemplate;
import com.genie.notification.email.application.MailCommand;
import com.genie.notification.email.application.TransactionalMailer;
import com.genie.payment.escrow.application.EscrowFacade;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Gọi trong transaction xác nhận, <b>sau khi</b> đã thử giải ngân: thư ghi đúng số tiền shop nhận của đơn (tiền ròng của ký
 * quỹ). Khóa chống trùng là khoản đòi hãng, nên mỗi kiện mất chỉ có một thư dù lệnh chạy lại. Lỗi email chỉ ghi log.
 */
@Component
class LostParcelMailer {

    private static final Logger log = LoggerFactory.getLogger(LostParcelMailer.class);
    static final String REFERENCE_TYPE = "CARRIER_CLAIM";

    private final TransactionalMailer mailer;
    private final EscrowFacade escrow;
    private final JdbcTemplate jdbc;
    private final String webUrl;

    LostParcelMailer(TransactionalMailer mailer, EscrowFacade escrow, JdbcTemplate jdbc,
                     @Value("${genie.web-url:http://localhost:4321}") String webUrl) {
        this.mailer = mailer;
        this.escrow = escrow;
        this.jdbc = jdbc;
        this.webUrl = webUrl;
    }

    /** @param returnLeg {@code true} = mất hàng khách trả trên đường về shop */
    void confirmed(long claimId, long orderId, String orderCode, long vendorUserId, boolean returnLeg) {
        try {
            EscrowFacade.EscrowSnapshot e = escrow.snapshot(orderId).orElseThrow();
            Map<String, Object> vars = new LinkedHashMap<>();
            vars.put("storeName", jdbc.query("SELECT shop_name FROM vendor_profiles WHERE user_id = ?",
                    (rs, i) -> rs.getString(1), vendorUserId).stream().findFirst().orElse(""));
            vars.put("code", orderCode);
            vars.put("returnLeg", returnLeg);
            vars.put("amount", MailFormat.vnd(e.netAmount()));
            vars.put("held", !"RELEASED".equals(e.status()));
            vars.put("orderUrl", webUrl + "/seller/orders");
            mailer.queue(MailCommand.of(vendorUserId, MailTemplate.LOST_PARCEL_SHOP, vars, REFERENCE_TYPE, claimId));
        } catch (RuntimeException ex) {
            log.warn("Không xếp được email LOST_PARCEL_SHOP cho khoản đòi {}: {}", claimId, ex.toString());
        }
    }
}
