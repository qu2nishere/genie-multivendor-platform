// Nhắc Finance Officer các lệnh đã duyệt chi quá 24 giờ chưa có xác nhận chuyển khoản (UC-ADM-05 b4; plan C9 I04.03)
package com.genie.payment.wallet.application;

import com.genie.notification.admin.application.AdminInboxFacade;
import com.genie.notification.admin.application.StaffAlertKind;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 09:00 giờ VN mỗi ngày: đếm lệnh {@code APPROVED} có {@code approved_at} cũ hơn 24 giờ (SePay chưa báo tiền ra) → một cảnh
 * báo {@code WITHDRAW_REQUEST} dẫn tới hàng "Chưa xác nhận" ({@code GET /admin/withdrawals?status=UNCONFIRMED}). Chỉ đọc +
 * ghi thông báo, không đổi lệnh rút — Finance Officer tự kiểm sao kê rồi "Xác nhận tay".
 */
@Component
public class UnconfirmedWithdrawalReminderJob {

    private static final Logger log = LoggerFactory.getLogger(UnconfirmedWithdrawalReminderJob.class);

    private final JdbcTemplate jdbc;
    private final AdminInboxFacade staff;
    private final Clock clock;

    public UnconfirmedWithdrawalReminderJob(JdbcTemplate jdbc, AdminInboxFacade staff, Clock clock) {
        this.jdbc = jdbc;
        this.staff = staff;
        this.clock = clock;
    }

    @Scheduled(cron = "${genie.wallet.unconfirmed-reminder-cron:0 0 9 * * *}", zone = "Asia/Ho_Chi_Minh")
    public void scheduled() {
        try {
            run();
        } catch (RuntimeException e) {
            log.error("Nhắc lệnh rút chưa xác nhận lỗi: {}", e.toString());
        }
    }

    /** Trả số lệnh chưa xác nhận (0 → không gửi gì). */
    public long run() {
        OffsetDateTime cutoff = OffsetDateTime.now(clock).minus(WithdrawalService.UNCONFIRMED_AFTER);
        Long count = jdbc.queryForObject("SELECT count(*) FROM withdrawal_requests WHERE status = 'APPROVED' AND approved_at < ?",
                Long.class, Timestamp.from(cutoff.toInstant()));
        long n = count == null ? 0 : count;
        if (n > 0) {
            staff.raiseNow(StaffAlertKind.WITHDRAW_REQUEST, n + " lệnh rút đã duyệt chi quá 24 giờ chưa xác nhận",
                    "SePay chưa báo tiền ra cho " + n + " lệnh rút. Kiểm sao kê ngân hàng rồi bấm \"Xác nhận tay\" kèm mã giao "
                            + "dịch, hoặc từ chối để trả tiền về ví shop.", "/admin/withdrawals?status=UNCONFIRMED");
        }
        return n;
    }
}
