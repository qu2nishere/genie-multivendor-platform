// Thông báo + email của rút tiền — UC-ADM-04 b6, UC-ADM-05 b6, UC-NOT-03 (plan C9 D13; plan C11 J08)
package com.genie.payment.wallet.application;

import com.genie.common.mail.MailFormat;
import com.genie.common.mail.MailTemplate;
import com.genie.notification.admin.application.AdminInboxFacade;
import com.genie.notification.admin.application.StaffAlertKind;
import com.genie.notification.email.application.MailCommand;
import com.genie.notification.email.application.TransactionalMailer;
import com.genie.notification.inbox.application.NotificationCommand;
import com.genie.notification.inbox.application.NotificationFacade;
import com.genie.notification.inbox.application.NotificationKind;
import com.genie.notification.inbox.application.NotificationLink;
import com.genie.payment.wallet.domain.WithdrawalRequest;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Gọi <b>trong</b> transaction nghiệp vụ (quy ước C11): thông báo hộp thư ({@link NotificationFacade#send}) và cảnh báo
 * nhân viên ({@link AdminInboxFacade#raise}) tự ghi sau commit; email xếp vào outbox ({@link TransactionalMailer#queue}) cùng
 * transaction — rollback thì không có gì. Loại thông báo của shop là {@code SYSTEM_ALERT} kèm {@code metadata.event}
 * (không thêm {@code NotificationType} mới — README 2026-11-28 mục 4). Số tài khoản luôn che (N5 của C11). Lỗi email chỉ ghi log.
 */
@Component
public class WithdrawalNotifier {

    private static final Logger log = LoggerFactory.getLogger(WithdrawalNotifier.class);
    static final String REFERENCE_TYPE = "WITHDRAWAL";

    private final NotificationFacade notifications;
    private final AdminInboxFacade staff;
    private final TransactionalMailer mailer;
    private final Clock clock;
    private final String webUrl;

    public WithdrawalNotifier(NotificationFacade notifications, AdminInboxFacade staff, TransactionalMailer mailer,
                              Clock clock, @Value("${genie.web-url:http://localhost:4321}") String webUrl) {
        this.notifications = notifications;
        this.staff = staff;
        this.mailer = mailer;
        this.clock = clock;
        this.webUrl = webUrl;
    }

    /** Shop vừa tạo lệnh: báo shop "đang chờ duyệt" + báo Finance Officer có lệnh mới (UC-ADM-04 b6). */
    public void requested(WithdrawalRequest r, long vendorUserId, String shopName) {
        String code = WithdrawalCodes.code(r.getId());
        String amount = MailFormat.vnd(r.getAmount());
        notifications.send(new NotificationCommand(vendorUserId, NotificationKind.SYSTEM_ALERT,
                "Đã gửi yêu cầu rút tiền " + code,
                "Lệnh rút " + amount + " về " + WithdrawalCodes.bankMasked(r.getBankName(), r.getBankAccountNumber())
                        + " đang chờ Genie duyệt (trong 24 giờ làm việc).", null,
                NotificationLink.of(NotificationLink.WITHDRAWAL, r.getId()), meta("WITHDRAWAL_REQUESTED", r)));
        staff.raise(StaffAlertKind.WITHDRAW_REQUEST, "Lệnh rút tiền mới " + code,
                (shopName == null || shopName.isBlank() ? "Một shop" : shopName) + " yêu cầu rút " + amount + ".",
                "/admin/withdrawals");
    }

    /** Đã duyệt chi — chờ chuyển khoản (UC-ADM-05 b2). */
    public void approved(WithdrawalRequest r, long vendorUserId, String shopName) {
        String code = WithdrawalCodes.code(r.getId());
        notifications.send(new NotificationCommand(vendorUserId, NotificationKind.SYSTEM_ALERT,
                "Lệnh rút " + code + " đã được duyệt",
                "Genie đang chuyển " + MailFormat.vnd(r.getAmount()) + " về tài khoản "
                        + WithdrawalCodes.bankMasked(r.getBankName(), r.getBankAccountNumber()) + ".", null,
                NotificationLink.of(NotificationLink.WITHDRAWAL, r.getId()), meta("WITHDRAWAL_APPROVED", r)));
        mail(vendorUserId, MailTemplate.WITHDRAWAL_APPROVED, r, shopName, Map.of());
    }

    /** Từ chối — tiền giữ đã trả về số dư khả dụng. */
    public void rejected(WithdrawalRequest r, long vendorUserId, String shopName, String reason) {
        String code = WithdrawalCodes.code(r.getId());
        Map<String, Object> meta = meta("WITHDRAWAL_REJECTED", r);
        meta.put("reason_code", r.getRejectionCode());
        notifications.send(new NotificationCommand(vendorUserId, NotificationKind.SYSTEM_ALERT,
                "Lệnh rút " + code + " bị từ chối",
                MailFormat.vnd(r.getAmount()) + " đã trả lại số dư khả dụng. Lý do: " + reason + ".", null,
                NotificationLink.of(NotificationLink.WITHDRAWAL, r.getId()), meta));
        mail(vendorUserId, MailTemplate.WITHDRAWAL_REJECTED, r, shopName, Map.of("reason", reason));
    }

    /** Tiền đã ra khỏi tài khoản sàn (UC-ADM-05 b6). */
    public void completed(WithdrawalRequest r, long vendorUserId, String shopName) {
        String code = WithdrawalCodes.code(r.getId());
        Map<String, Object> meta = meta("WITHDRAWAL_COMPLETED", r);
        meta.put("bank_reference", r.getBankReference());
        notifications.send(new NotificationCommand(vendorUserId, NotificationKind.SYSTEM_ALERT,
                "Lệnh rút " + code + " đã hoàn tất",
                MailFormat.vnd(r.getAmount()) + " đã chuyển về " + WithdrawalCodes.bankMasked(r.getBankName(),
                        r.getBankAccountNumber()) + " (mã giao dịch " + r.getBankReference() + ").", null,
                NotificationLink.of(NotificationLink.WITHDRAWAL, r.getId()), meta));
        Map<String, Object> extra = new LinkedHashMap<>();
        extra.put("bankReference", r.getBankReference() == null ? "" : r.getBankReference());
        extra.put("completedAt", MailFormat.dateTime(r.getProcessedAt() == null ? OffsetDateTime.now(clock) : r.getProcessedAt()));
        mail(vendorUserId, MailTemplate.WITHDRAWAL_COMPLETED, r, shopName, extra);
    }

    private void mail(long vendorUserId, MailTemplate template, WithdrawalRequest r, String shopName,
                      Map<String, Object> extra) {
        try {
            Map<String, Object> vars = new LinkedHashMap<>();
            vars.put("storeName", shopName == null ? "" : shopName);
            vars.put("code", WithdrawalCodes.code(r.getId()));
            vars.put("amount", MailFormat.vnd(r.getAmount()));
            vars.put("bankName", r.getBankName() == null ? "" : r.getBankName());
            vars.put("accountMasked", MailFormat.maskAccount(r.getBankAccountNumber()));
            vars.put("walletUrl", webUrl + "/seller/wallet");
            vars.putAll(extra);
            mailer.queue(MailCommand.of(vendorUserId, template, vars, REFERENCE_TYPE, r.getId()));
        } catch (RuntimeException e) {
            log.warn("Không xếp được email {} cho lệnh rút {}: {}", template, r.getId(), e.toString());
        }
    }

    private static Map<String, Object> meta(String event, WithdrawalRequest r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("event", event);
        m.put("withdrawal_id", r.getId());
        m.put("code", WithdrawalCodes.code(r.getId()));
        m.put("amount", r.getAmount().longValue());
        return m;
    }
}
