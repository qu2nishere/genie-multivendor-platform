// Khớp lại giao dịch ngân hàng lỗi tạm: job 5 phút, ngay khi gỡ phong tỏa, nút "Khớp lại" (plan sửa sổ cái L02.02–L02.04, L02.06)
package com.genie.payment.sepay.application;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.payment.event.EscrowUnfrozenEvent;
import com.genie.payment.sepay.domain.BankTransaction;
import com.genie.payment.sepay.domain.BankTransactionRepository;
import com.genie.payment.sepay.domain.BankTransactionStatus;
import com.genie.payment.sepay.domain.TransferType;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Chỉ tự thử giao dịch có {@code note} bắt đầu {@code ERROR:} (lỗi khi ghi nhận, vd ký quỹ đang khóa) trong 24 giờ đầu,
 * tối đa {@value SepayWebhookService#MAX_RETRIES} lần. Lệch số tiền / sai mã không tự thử — chờ người (nút "Khớp lại").
 * Mỗi lần khớp khóa dòng giao dịch nên hai luồng cùng chạy chỉ ghi một lần.
 */
@Service
public class BankRematchService {

    private static final Logger log = LoggerFactory.getLogger(BankRematchService.class);
    static final Duration WINDOW = Duration.ofHours(24);
    static final int BATCH = 100;

    /** Một dòng màn "Giao dịch chưa khớp" (API 11.20). {@code reason} = mã đã tách khỏi {@code note}. */
    public record Row(long id, long sepayId, String transferType, long amount, String content, String referenceCode,
                      OffsetDateTime transactionDate, String status, String note, String reason, int retryCount,
                      boolean autoRetry, OffsetDateTime createdAt) {
    }

    public record Rows(List<Row> items, long total) {
    }

    private final BankTransactionRepository bank;
    private final SepayWebhookService webhook;
    private final JdbcTemplate jdbc;

    public BankRematchService(BankTransactionRepository bank, SepayWebhookService webhook, JdbcTemplate jdbc) {
        this.bank = bank;
        this.webhook = webhook;
        this.jdbc = jdbc;
    }

    @Scheduled(fixedDelayString = "${genie.payment.bank-rematch-interval:PT5M}", initialDelayString = "PT3M")
    public void scheduled() {
        int matched = run();
        if (matched > 0) {
            log.info("Khớp lại được {} giao dịch ngân hàng", matched);
        }
    }

    /** Một lượt job; trả số giao dịch đã khớp. {@code created_at} là giờ hệ thống nên mốc 24 giờ tính theo giờ hệ thống. */
    public int run() {
        OffsetDateTime since = OffsetDateTime.now().minus(WINDOW);
        int matched = 0;
        for (Long id : bank.findErrorIdsSince(since, PageRequest.of(0, BATCH))) {
            BankTransaction b = bank.findById(id).orElse(null);
            if (b == null || SepayWebhookService.failedAttempts(b.getNote()) > SepayWebhookService.MAX_RETRIES) {
                continue;   // đã thử đủ — chờ người
            }
            try {
                if (BankTransactionStatus.MATCHED.name().equals(webhook.rematch(id).status())) {
                    matched++;
                }
            } catch (RuntimeException e) {
                log.warn("Khớp lại giao dịch ngân hàng {} lỗi: {}", id, e.toString());
            }
        }
        return matched;
    }

    /**
     * Gỡ phong tỏa (L02.04): sau commit, khớp lại ngay tiền ra {@code TRRF…} của đơn đó đang lỗi — không chờ lượt job. Đọc
     * mã yêu cầu trả hàng của đơn qua read-model {@code refund_requests} (payment không import support).
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onUnfrozen(EscrowUnfrozenEvent event) {
        Set<Long> requestIds = new HashSet<>(jdbc.queryForList(
                "SELECT id FROM refund_requests WHERE order_id = ?", Long.class, event.orderId()));
        if (requestIds.isEmpty()) {
            return;
        }
        for (Long id : bank.findErrorIdsSince(OffsetDateTime.now().minusDays(30), PageRequest.of(0, 500))) {
            bank.findById(id).filter(b -> b.getTransferType() == TransferType.OUT)
                    .flatMap(b -> ContentCodeParser.parse(b.getContent(), b.getCode()))
                    .filter(c -> ContentCodeParser.REFUND.equals(c.prefix()) && requestIds.contains(c.id()))
                    .ifPresent(c -> {
                        try {
                            webhook.rematch(id);
                        } catch (RuntimeException e) {
                            log.warn("Khớp lại {} sau khi gỡ phong tỏa lỗi: {}", id, e.toString());
                        }
                    });
        }
    }

    /** Nút "Khớp lại" (API 11.20 🔁) — đã khớp thì trả nguyên trạng. */
    public Row rematchByStaff(long id) {
        webhook.rematch(id);
        return bank.findById(id).map(BankRematchService::row).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public Rows list(String status, String type, int page, int size) {
        BankTransactionStatus s = parse(BankTransactionStatus.class, status == null ? "UNMATCHED" : status, "status");
        TransferType t = type == null || type.isBlank() ? null : parse(TransferType.class, type, "type");
        Page<BankTransaction> p = bank.search(s, t, PageRequest.of(Math.max(page, 1) - 1, Math.min(Math.max(size, 1), 100)));
        return new Rows(p.getContent().stream().map(BankRematchService::row).toList(), p.getTotalElements());
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String raw, String field) {
        try {
            return Enum.valueOf(type, raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "Giá trị " + field + " không hợp lệ.");
        }
    }

    static Row row(BankTransaction b) {
        int failed = SepayWebhookService.failedAttempts(b.getNote());
        return new Row(b.getId(), b.getSepayId(), b.getTransferType().name(), b.getAmount().setScale(0, RoundingMode.DOWN)
                .longValueExact(), b.getContent(), b.getReferenceCode(), b.getTransactionDate(), b.getStatus().name(),
                b.getNote(), reason(b.getNote()), Math.max(failed - 1, 0),
                failed > 0 && failed <= SepayWebhookService.MAX_RETRIES, b.getCreatedAt());
    }

    /** Mã lý do đứng đầu {@code note}: {@code ERROR: X #2} → {@code ERROR}, {@code AMOUNT_MISMATCH: …} → {@code AMOUNT_MISMATCH}. */
    static String reason(String note) {
        if (note == null || note.isBlank()) {
            return null;
        }
        String head = note.split("[:\\s]", 2)[0];
        if (head.startsWith("NO_MATCHER_FOR_")) {
            return "NO_MATCHER";
        }
        return head.toUpperCase(Locale.ROOT);
    }
}
