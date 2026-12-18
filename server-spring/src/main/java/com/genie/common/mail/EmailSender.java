package com.genie.common.mail;

import java.util.Locale;
import java.util.Map;

/**
 * Cổng gửi email (plan AUTH D12 — đặt ở {@code common} để {@code auth} và {@code notification} cùng dùng mà không phụ thuộc
 * nhau). Đặt tên {@code EmailSender} để không trùng {@code org.springframework.mail.MailSender}.
 * <ul>
 *   <li>{@link #send} — đường <b>gửi ngay</b> (OTP, cảnh báo bảo mật): bản SMTP tự thử lại trong luồng gọi; lỗi sau khi
 *       đã thử lại → ném {@link org.springframework.mail.MailException}.</li>
 *   <li>{@link #sendOnce} — gửi <b>một lần</b>, không thử lại: dùng cho outbox email (plan C11 D4, G5) — thử lại do
 *       outbox lo theo lịch backoff, không lồng hai lớp thử lại.</li>
 * </ul>
 */
public interface EmailSender {

    void send(String to, MailTemplate template, Map<String, Object> variables, Locale locale);

    default void sendOnce(String to, MailTemplate template, Map<String, Object> variables, Locale locale) {
        send(to, template, variables, locale);
    }
}
