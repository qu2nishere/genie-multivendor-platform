package com.genie.support;

import com.genie.common.mail.EmailSender;
import com.genie.common.mail.MailTemplate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.mail.MailSendException;

/**
 * Thay SMTP trong test: ghi lại thư đã "gửi" để test đọc mã OTP / kiểm nội dung (plan AUTH A01.08).
 */
public class FakeEmailSender implements EmailSender {

    public record SentMail(String to, MailTemplate template, Map<String, Object> variables, Locale locale) {
    }

    private final List<SentMail> sent = new CopyOnWriteArrayList<>();
    /** Số lần gửi tiếp theo sẽ lỗi như SMTP sập (outbox C11); âm = lỗi mãi. */
    private final AtomicInteger failuresLeft = new AtomicInteger();
    private final AtomicInteger attempts = new AtomicInteger();

    @Override
    public void send(String to, MailTemplate template, Map<String, Object> variables, Locale locale) {
        attempts.incrementAndGet();
        int left = failuresLeft.get();
        if (left < 0 || (left > 0 && failuresLeft.compareAndSet(left, left - 1))) {
            throw new MailSendException("SMTP giả lập lỗi (FakeEmailSender)");
        }
        sent.add(new SentMail(to, template, variables == null ? Map.of() : new java.util.HashMap<>(variables), locale));
    }

    /** {@code n} lần gửi tới sẽ lỗi. */
    public void failNext(int n) {
        failuresLeft.set(n);
    }

    /** Mọi lần gửi đều lỗi tới khi {@link #clear}. */
    public void failAlways() {
        failuresLeft.set(-1);
    }

    /** Tổng số lần đã thử gửi (kể cả lỗi). */
    public int attempts() {
        return attempts.get();
    }

    public List<SentMail> sent() {
        return List.copyOf(sent);
    }

    public Optional<SentMail> last(String to, MailTemplate template) {
        for (int i = sent.size() - 1; i >= 0; i--) {
            SentMail m = sent.get(i);
            if (m.to().equals(to) && m.template() == template) {
                return Optional.of(m);
            }
        }
        return Optional.empty();
    }

    /** Mã OTP trong thư gần nhất gửi tới {@code to}. */
    public String lastOtp(String to) {
        return last(to, MailTemplate.OTP).map(m -> String.valueOf(m.variables().get("otp")))
                .orElseThrow(() -> new AssertionError("Chưa có email OTP gửi tới " + to));
    }

    public void clear() {
        sent.clear();
        failuresLeft.set(0);
        attempts.set(0);
    }
}
