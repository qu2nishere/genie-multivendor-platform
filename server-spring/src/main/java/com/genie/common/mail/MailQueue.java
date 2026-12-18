// Cổng outbox email cho module không được import notification (auth, catalog…) — plan 2026-12-06 C11 D6, J09
package com.genie.common.mail;

import java.util.Map;

/**
 * Do {@code notification.email.application.TransactionalMailer} cài. Đặt ở {@code common} vì {@code auth} không được phụ
 * thuộc {@code notification} (đã có cạnh {@code notification → auth}; chiều ngược lại tạo vòng — ModuleBoundaryTest).
 * <ul>
 *   <li>{@link #queueNow} — xếp thư vào outbox trong <b>transaction riêng</b>: dùng ở listener {@code AFTER_COMMIT} cũ (nghiệp
 *       vụ đã commit) — thư được gửi trên luồng riêng, lỗi thì thử lại theo lịch outbox, có nhật ký.</li>
 *   <li>{@link #logSent} / {@link #logFailed} — nhật ký cho thư gửi ngay (OTP, cảnh báo bảo mật, lời mời nhân viên — N6).</li>
 * </ul>
 * Không ném lỗi ra ngoài.
 */
public interface MailQueue {

    void queueNow(long userId, MailTemplate template, Map<String, Object> variables, String referenceType,
                  String referenceId);

    void logSent(long userId, MailTemplate template, String to);

    void logFailed(long userId, MailTemplate template, String to, String error);
}
