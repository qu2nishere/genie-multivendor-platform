package com.genie.common.mail;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.io.UnsupportedEncodingException;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.MailException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Component;
import org.thymeleaf.ITemplateEngine;

/**
 * Gửi email qua SMTP (Mailpit ở local, Gmail SMTP / Mailtrap khi demo — TS 3.2): {@code multipart/alternative} gồm bản
 * chữ thuần + HTML, ảnh thương hiệu đính kèm inline (plan C11 N4). Timeout 10 s (cấu hình {@code spring.mail.properties}).
 * {@link #send} thử lại 3 lần 2 s / 4 s (TS 10.2) cho đường gửi ngay; {@link #sendOnce} gửi một lần cho outbox (C11 G5).
 */
@Component
public class SmtpEmailSender implements EmailSender {

    private final JavaMailSender mailSender;
    private final MailRenderer renderer;
    private final String from;

    public SmtpEmailSender(JavaMailSender mailSender, ITemplateEngine templateEngine,
                           @Value("${genie.mail-from:no-reply@genie.local}") String from,
                           @Value("${genie.web-url:http://localhost:4321}") String webUrl) {
        this.mailSender = mailSender;
        this.renderer = new MailRenderer(templateEngine, webUrl);
        this.from = from;
    }

    @Override
    @Retryable(retryFor = MailException.class, maxAttempts = 3, backoff = @Backoff(delay = 2000, multiplier = 2))
    public void send(String to, MailTemplate template, Map<String, Object> variables, Locale locale) {
        deliver(to, template, variables, locale);
    }

    @Override
    public void sendOnce(String to, MailTemplate template, Map<String, Object> variables, Locale locale) {
        deliver(to, template, variables, locale);
    }

    private void deliver(String to, MailTemplate template, Map<String, Object> variables, Locale locale) {
        MailRenderer.RenderedMail mail = renderer.render(template, variables, locale);
        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");   // multipart: chữ thuần + HTML + ảnh inline
            // Hộp thư hiện tên "Genie Shop" thay cho địa chỉ; MAIL_FROM dạng "Tên <địa chỉ>" thì giữ nguyên tên đó
            if (from.contains("<")) {
                helper.setFrom(from);
            } else {
                helper.setFrom(from, MailBranding.SHOP_NAME);
            }
            helper.setTo(to);
            helper.setSubject(mail.subject());
            helper.setText(mail.text(), mail.html());
            // Chỉ đính kèm ảnh mẫu thật sự dùng — ảnh thừa sẽ hiện thành tệp đính kèm trong Gmail
            if (mail.html().contains("cid:" + MailBranding.BANNER_CID)) {
                helper.addInline(MailBranding.BANNER_CID, new ClassPathResource(MailBranding.BANNER_FILE), "image/jpeg");
            }
            if (mail.html().contains("cid:" + MailBranding.LIGHT_CID)) {
                helper.addInline(MailBranding.LIGHT_CID, new ClassPathResource(MailBranding.LIGHT_FILE), "image/png");
            }
        } catch (MessagingException | UnsupportedEncodingException e) {
            throw new MailPreparationException("Không dựng được email " + template, e);
        }
        mailSender.send(message);
    }
}
