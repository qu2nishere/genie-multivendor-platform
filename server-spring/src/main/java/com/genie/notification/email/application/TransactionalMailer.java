// Cửa duy nhất để module khác gửi email giao dịch qua outbox (UC-NOT-03; plan 2026-12-06 C11 D4, D6, D9, D10, N1, N7, N8)
package com.genie.notification.email.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.common.mail.MailFormat;
import com.genie.common.mail.MailQueue;
import com.genie.common.mail.MailTemplate;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * <ul>
 *   <li>{@link #queue} — gọi <b>bên trong</b> transaction nghiệp vụ (bắt buộc — như {@code MANDATORY}): ghi một dòng
 *       {@code notifications} kênh {@code EMAIL} trạng thái {@code PENDING}; transaction commit → gửi trên luồng riêng,
 *       rollback → không có thư (N1). Listener của module nguồn gọi từ {@code @EventListener} đồng bộ (D8).</li>
 *   <li>{@link #logSent} / {@link #logFailed} — nhật ký cho thư <b>gửi ngay</b> (OTP, cảnh báo bảo mật — D6, N6): ghi dòng
 *       trạng thái cuối trong transaction riêng, không chứa biến của thư.</li>
 * </ul>
 * Không bao giờ ném lỗi nghiệp vụ ra ngoài (N8): thiếu email / tài khoản đã xóa / trùng → bỏ qua. Không dùng
 * {@code @Transactional} trên các hàm này — lỗi đi qua proxy giao dịch sẽ đánh dấu rollback cả transaction tiền / tồn.
 */
@Component
public class TransactionalMailer implements MailQueue {

    private static final Logger log = LoggerFactory.getLogger(TransactionalMailer.class);

    /** Mẫu lặp được (không "một lần"): cùng người + mẫu + đối tượng trong khoảng này chỉ gửi một thư (D10). */
    static final Duration REPEAT_WINDOW = Duration.ofMinutes(10);

    private final MailOutbox outbox;
    private final MailDispatcher dispatcher;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final TransactionTemplate requiresNew;

    TransactionalMailer(MailOutbox outbox, MailDispatcher dispatcher, ObjectMapper objectMapper, Clock clock,
                        PlatformTransactionManager transactionManager) {
        this.outbox = outbox;
        this.dispatcher = dispatcher;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.requiresNew = new TransactionTemplate(transactionManager);
        this.requiresNew.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /**
     * Xếp một email vào outbox trong transaction hiện tại.
     *
     * @return id dòng outbox; rỗng khi bỏ qua (không có người nhận hợp lệ, trùng, lỗi ghi — đã log)
     * @throws IllegalStateException khi gọi ngoài transaction (lỗi lập trình — dùng {@code @EventListener} đồng bộ)
     */
    public Optional<Long> queue(MailCommand cmd) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("TransactionalMailer.queue phải chạy trong transaction nghiệp vụ ("
                    + cmd.template() + ")");
        }
        try {
            Optional<MailOutbox.Recipient> recipient = outbox.recipient(cmd.userId());
            if (recipient.isEmpty()) {
                log.debug("Bỏ qua email {} — người dùng {} không có email hợp lệ", cmd.template(), cmd.userId());
                return Optional.empty();
            }
            OffsetDateTime now = OffsetDateTime.now(clock);
            MailTemplate template = cmd.template();
            String dedupe = template.once() && cmd.referenceId() != null
                    ? template.name() + ":" + cmd.referenceType() + ":" + cmd.referenceId() : null;
            if (!template.once() && cmd.referenceId() != null && outbox.queuedSince(cmd.userId(), template.name(),
                    cmd.referenceType(), cmd.referenceId(), now.minus(REPEAT_WINDOW))) {
                log.debug("Bỏ qua email {} lặp lại cho người dùng {} / {} {}", template, cmd.userId(),
                        cmd.referenceType(), cmd.referenceId());
                return Optional.empty();
            }
            MailOutbox.Recipient r = recipient.get();
            Map<String, Object> vars = new LinkedHashMap<>(cmd.variables());
            vars.putIfAbsent("name", r.name());
            String locale = "en".equals(r.language()) ? "en" : "vi";
            Optional<Long> id = outbox.insert(cmd.userId(), template.notificationType(), template.name(),
                    template.subject(Locale.forLanguageTag(locale), vars), r.email(), locale,
                    objectMapper.writeValueAsString(vars), cmd.referenceType(), cmd.referenceId(), dedupe, "PENDING", 0,
                    null, now, null, now);
            if (id.isEmpty()) {
                log.debug("Email {} cho người dùng {} đã xếp trước đó ({})", template, cmd.userId(), dedupe);
                return id;
            }
            long mailId = id.get();
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatcher.dispatch(List.of(mailId));
                }
            });
            return id;
        } catch (JsonProcessingException | RuntimeException e) {
            log.warn("Không xếp được email {} cho người dùng {}: {}", cmd.template(), cmd.userId(), e.toString());
            return Optional.empty();
        }
    }

    /**
     * Xếp thư trong transaction riêng (đã commit nghiệp vụ — listener {@code AFTER_COMMIT} cũ; cổng {@link MailQueue}).
     * Thư gửi sau khi transaction riêng này commit.
     */
    @Override
    public void queueNow(long userId, MailTemplate template, Map<String, Object> variables, String referenceType,
                         String referenceId) {
        try {
            requiresNew.executeWithoutResult(s -> queue(new MailCommand(userId, template, variables, referenceType,
                    referenceId)));
        } catch (RuntimeException e) {
            log.warn("Không xếp được email {} cho người dùng {}: {}", template, userId, e.toString());
        }
    }

    /** Nhiều email trong cùng transaction (vd khách + từng shop của một phiên). */
    public void queueAll(List<MailCommand> cmds) {
        cmds.forEach(this::queue);
    }

    /** Nhật ký thư gửi ngay đã đi (D6). {@code to} = địa chỉ thực gửi. */
    @Override
    public void logSent(long userId, MailTemplate template, String to) {
        log(userId, template, to, "SENT", null);
    }

    /** Nhật ký thư gửi ngay thất bại sau khi đã thử lại trong luồng (D6) — không gửi lại từ outbox. */
    @Override
    public void logFailed(long userId, MailTemplate template, String to, String error) {
        log(userId, template, to, "FAILED", error);
    }

    /**
     * Ghi trong transaction riêng <b>sau khi</b> transaction hiện tại (nếu có) kết thúc — thư đã đi dù nghiệp vụ commit hay
     * rollback; ghi ngay giữa chừng có thể chờ khóa dòng {@code users} mà transaction ngoài đang giữ (khóa ngoại) → kẹt.
     */
    private void log(long userId, MailTemplate template, String to, String status, String error) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int completionStatus) {
                    writeLog(userId, template, to, status, error);
                }
            });
        } else {
            writeLog(userId, template, to, status, error);
        }
    }

    private void writeLog(long userId, MailTemplate template, String to, String status, String error) {
        try {
            requiresNew.executeWithoutResult(s -> {
                OffsetDateTime now = OffsetDateTime.now(clock);
                outbox.insert(userId, template.notificationType(), template.name(),
                        template.subject(Locale.forLanguageTag("vi"), Map.of()), to, "vi", null, null, null, null,
                        status, "SENT".equals(status) ? 0 : 1, "SENT".equals(status) ? now : null, null, error, now);
            });
        } catch (RuntimeException e) {
            log.warn("Không ghi được nhật ký email {} tới {}: {}", template, MailFormat.maskEmail(to), e.toString());
        }
    }
}
