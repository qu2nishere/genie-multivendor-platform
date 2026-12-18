// Webhook SePay — ghi sổ ngân hàng trước, khớp sau, luôn 200 (UC-PAY-03 nhánh SePay; API 12.1; plan C3 D8, N5, E06.02)
package com.genie.payment.sepay.application;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import com.genie.notification.admin.application.AdminInboxFacade;
import com.genie.notification.admin.application.StaffAlertKind;
import com.genie.payment.sepay.application.ContentCodeParser.ParsedCode;
import com.genie.payment.sepay.domain.BankTransaction;
import com.genie.payment.sepay.domain.BankTransactionRepository;
import com.genie.payment.sepay.domain.BankTransactionStatus;
import com.genie.payment.sepay.domain.BankTransferMatchType;
import com.genie.payment.sepay.domain.TransferType;
import com.genie.payment.vnpay.application.PaymentProperties;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * (1) Kiểm {@code Authorization: Apikey …} (so sánh hằng thời gian) — sai → không ghi gì. (2) Ghi một dòng
 * {@code bank_transactions} (transaction riêng; trùng {@code id} SePay → bỏ qua — webhook gửi lại). (3) Khớp trong
 * transaction khác bằng bộ khớp đã đăng ký; lỗi khi khớp chỉ đánh dấu {@code UNMATCHED} (dòng sổ ngân hàng vẫn còn).
 * Luôn trả {@code 200 {"success": true}} để SePay không gửi lại vô hạn.
 */
@Service
public class SepayWebhookService {

    private static final Logger log = LoggerFactory.getLogger(SepayWebhookService.class);
    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter SEPAY_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** Body SePay (camelCase — không theo chiến lược snake_case chung của API). */
    @JsonNaming(PropertyNamingStrategies.LowerCamelCaseStrategy.class)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SepayPayload(Long id, String gateway, String transactionDate, String accountNumber, String code,
                               String content, String transferType, BigDecimal transferAmount, BigDecimal accumulated,
                               String subAccount, String referenceCode, String description) {
    }

    /** Kết quả cho người gọi nội bộ (giả lập / test); webhook thật chỉ trả {@code success}. */
    public record Outcome(boolean authorized, boolean duplicate, Long bankTransactionId, String status, String note) {
    }

    private final PaymentProperties props;
    private final BankTransactionRepository bank;
    private final List<BankTransferMatcher> matchers;
    private final AdminInboxFacade alerts;
    private final ObjectMapper json;
    private final TransactionTemplate tx;

    public SepayWebhookService(PaymentProperties props, BankTransactionRepository bank, List<BankTransferMatcher> matchers,
                               AdminInboxFacade alerts, ObjectMapper json, PlatformTransactionManager txManager) {
        this.props = props;
        this.bank = bank;
        this.matchers = matchers;
        this.alerts = alerts;
        this.json = json;
        this.tx = new TransactionTemplate(txManager);
    }

    public Outcome receive(String authorization, String rawBody) {
        if (!authorized(authorization)) {
            log.warn("Webhook SePay sai Apikey — bỏ qua");
            return new Outcome(false, false, null, null, "UNAUTHORIZED");
        }
        SepayPayload p;
        try {
            p = json.readValue(rawBody, SepayPayload.class);
        } catch (Exception e) {
            log.warn("Webhook SePay body không đọc được: {}", e.getMessage());
            return new Outcome(true, false, null, null, "BAD_BODY");
        }
        if (p.id() == null || p.transferAmount() == null || p.transferType() == null) {
            return new Outcome(true, false, null, null, "MISSING_FIELDS");
        }
        Long bankId;
        try {
            bankId = tx.execute(s -> {
                if (bank.existsBySepayId(p.id())) {
                    return null;
                }
                return bank.saveAndFlush(BankTransaction.builder().sepayId(p.id())
                        .transferType("out".equalsIgnoreCase(p.transferType()) ? TransferType.OUT : TransferType.IN)
                        .amount(p.transferAmount()).content(cut(p.content(), 1000)).code(cut(p.code(), 100))
                        .referenceCode(cut(p.referenceCode(), 100)).accountNumber(cut(p.accountNumber(), 50))
                        .gateway(cut(p.gateway(), 100)).transactionDate(parseTime(p.transactionDate()))
                        .status(BankTransactionStatus.UNMATCHED).rawJson(rawBody).build()).getId();
            });
        } catch (DataIntegrityViolationException e) {
            bankId = null;   // hai webhook cùng id tới song song — dòng kia đã ghi
        }
        if (bankId == null) {
            return new Outcome(true, true, null, null, "DUPLICATE");
        }
        long id = bankId;
        try {
            return tx.execute(s -> route(id));
        } catch (RuntimeException e) {
            log.error("Khớp giao dịch ngân hàng {} lỗi — để UNMATCHED: {}", id, e.toString());
            tx.executeWithoutResult(s -> bank.findById(id).ifPresent(b -> {
                b.unmatched("ERROR: " + e.getClass().getSimpleName());
                bank.save(b);
            }));
            return new Outcome(true, false, id, BankTransactionStatus.UNMATCHED.name(), "ERROR");
        }
    }

    private Outcome route(long id) {
        BankTransaction b = bank.findById(id).orElseThrow();
        Optional<ParsedCode> code = ContentCodeParser.parse(b.getContent(), b.getCode());
        BankTransferMatcher.Incoming in = new BankTransferMatcher.Incoming(b.getId(), b.getSepayId(),
                b.getTransferType().name(), b.getAmount().longValue(), b.getContent(), b.getReferenceCode(),
                b.getAccountNumber(), b.getTransactionDate(), code.map(ParsedCode::prefix).orElse(null),
                code.map(ParsedCode::id).orElse(null), b.getRawJson());
        BankTransferMatcher matcher = matchers.stream().filter(m -> m.supports(in)).findFirst().orElse(null);
        if (matcher == null) {
            if (b.getTransferType() == TransferType.OUT && code.isEmpty()) {
                b.ignored("NO_CODE");                         // tiền ra không mang mã của sàn (phí ngân hàng…)
            } else {
                b.unmatched(code.isEmpty() ? "NO_CODE" : "NO_MATCHER_FOR_" + code.get().prefix());
                if (b.getTransferType() == TransferType.IN) {
                    alertUnmatched(b);
                }
            }
            bank.save(b);
            return new Outcome(true, false, b.getId(), b.getStatus().name(), b.getNote());
        }
        BankTransferMatcher.Result r = matcher.match(in);
        if (r.matched()) {
            b.matched(BankTransferMatchType.valueOf(r.matchedType()), r.matchedId());
            b.setNote(r.note());
        } else {
            b.unmatched(r.note());
            alertUnmatched(b);
        }
        bank.save(b);
        return new Outcome(true, false, b.getId(), b.getStatus().name(), b.getNote());
    }

    private void alertUnmatched(BankTransaction b) {
        alerts.raise(StaffAlertKind.SYSTEM_ALERT, "Giao dịch ngân hàng chưa khớp — cần xử lý tay",
                (b.getTransferType() == TransferType.IN ? "Tiền vào " : "Tiền ra ") + b.getAmount().toPlainString()
                        + "₫, nội dung \"" + (b.getContent() == null ? "" : b.getContent()) + "\" (SePay #" + b.getSepayId()
                        + "): " + b.getNote(), "/admin/finance");
    }

    private boolean authorized(String header) {
        String key = props.sepay().apiKey();
        if (key == null || key.isBlank() || header == null) {
            return false;
        }
        String expected = "Apikey " + key;
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                header.trim().getBytes(StandardCharsets.UTF_8));
    }

    private static OffsetDateTime parseTime(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(s.trim(), SEPAY_TIME).atZone(VN).toOffsetDateTime();
        } catch (Exception e) {
            return null;
        }
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
