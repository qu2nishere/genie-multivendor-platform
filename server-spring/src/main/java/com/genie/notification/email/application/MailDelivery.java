// Gửi một email đã claim rồi ghi kết quả (UC-NOT-03 b2, b5; plan 2026-12-06 C11 D4, D5, D12)
package com.genie.notification.email.application;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.common.mail.EmailSender;
import com.genie.common.mail.MailFormat;
import com.genie.common.mail.MailTemplate;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Dựng lại biến từ {@code metadata_json}, gửi <b>một lần</b> ({@link EmailSender#sendOnce}); thành công → {@code SENT};
 * lỗi → {@code FAILED} + lần gửi kế theo {@link MailBackoff}, hết lượt thì log ERROR. Không bao giờ ném lỗi ra ngoài.
 * Log che email người nhận.
 */
@Component
class MailDelivery {

    private static final Logger log = LoggerFactory.getLogger(MailDelivery.class);
    private static final TypeReference<Map<String, Object>> VARS = new TypeReference<>() {
    };

    private final MailOutbox outbox;
    private final EmailSender sender;
    private final MailBackoff backoff;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    MailDelivery(MailOutbox outbox, EmailSender sender, MailBackoff backoff, ObjectMapper objectMapper, Clock clock) {
        this.outbox = outbox;
        this.sender = sender;
        this.backoff = backoff;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    void deliver(MailOutbox.OutboxMail mail) {
        try {
            MailTemplate template = MailTemplate.valueOf(mail.templateKey());
            Map<String, Object> vars = mail.variablesJson() == null ? Map.of()
                    : objectMapper.readValue(mail.variablesJson(), VARS);
            sender.sendOnce(mail.recipientEmail(), template, vars,
                    Locale.forLanguageTag(mail.locale() == null ? "vi" : mail.locale()));
        } catch (Exception e) {
            fail(mail, e);
            return;
        }
        try {
            outbox.markSent(mail.id(), OffsetDateTime.now(clock));
            log.info("Đã gửi email {} #{} tới {} (lần {})", mail.templateKey(), mail.id(),
                    MailFormat.maskEmail(mail.recipientEmail()), mail.retryCount() + 1);
        } catch (RuntimeException e) {
            // Thư đã đi nhưng không ghi được SENT — hết hạn thuê job có thể gửi lại một lần (chấp nhận "ít nhất một lần")
            log.error("Đã gửi email #{} nhưng không ghi được trạng thái: {}", mail.id(), e.toString());
        }
    }

    private void fail(MailOutbox.OutboxMail mail, Exception e) {
        int failures = mail.retryCount() + 1;
        OffsetDateTime now = OffsetDateTime.now(clock);
        OffsetDateTime next = e instanceof IllegalArgumentException ? null : backoff.nextAttempt(failures, now);
        String error = e.getClass().getSimpleName() + ": " + e.getMessage();
        try {
            outbox.markFailed(mail.id(), failures, error, next);
        } catch (RuntimeException ex) {
            log.error("Không ghi được lỗi gửi email #{}: {}", mail.id(), ex.toString());
            return;
        }
        if (next == null) {
            log.error("Email {} #{} tới {} thất bại {} lần — dừng gửi lại: {}", mail.templateKey(), mail.id(),
                    MailFormat.maskEmail(mail.recipientEmail()), failures, error);
        } else {
            log.warn("Email {} #{} tới {} lỗi lần {} — gửi lại lúc {}: {}", mail.templateKey(), mail.id(),
                    MailFormat.maskEmail(mail.recipientEmail()), failures, next, error);
        }
    }
}
