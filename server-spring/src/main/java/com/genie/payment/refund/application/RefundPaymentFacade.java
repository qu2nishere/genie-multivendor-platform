// Cửa hoàn tiền của payment cho support (UC-SUP-04; plan C8 D10, D11, N4, U05.02–U05.03) — payment không import support
package com.genie.payment.refund.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.common.domain.PaymentStatus;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.notification.admin.application.AdminInboxFacade;
import com.genie.notification.admin.application.StaffAlertKind;
import com.genie.payment.event.PaymentRefundSucceededEvent;
import com.genie.payment.ledger.application.LedgerGroup;
import com.genie.payment.ledger.application.LedgerPoster;
import com.genie.payment.ledger.domain.FinancialEventType;
import com.genie.payment.ledger.domain.LedgerAccount;
import com.genie.payment.vnpay.application.VnpayRefundGateway;
import com.genie.payment.vnpay.domain.PaymentRefund;
import com.genie.payment.vnpay.domain.PaymentRefundMethod;
import com.genie.payment.vnpay.domain.PaymentRefundRepository;
import com.genie.payment.vnpay.domain.PaymentRefundStatus;
import com.genie.payment.vnpay.domain.PaymentTransaction;
import com.genie.payment.vnpay.domain.PaymentTransactionRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Lệnh hoàn ({@code payment_refunds}) — mỗi yêu cầu trả hàng đúng một dòng, thử lại dùng chính dòng đó:
 * <ul>
 *   <li>{@link #open} (transaction của support): VNPay → {@code VNPAY_API}; VietQR / COD → {@code MANUAL_TRANSFER}
 *   (Staff chuyển khoản nội dung {@code TRRF{id}}, SePay xác nhận — {@code RefundTransferMatcher}).</li>
 *   <li>{@link #executeGateway} gọi VNPay <b>ngoài</b> transaction (N4): tx 1 đánh dấu lần gọi → gọi cổng → tx 2 ghi kết quả.</li>
 *   <li>Thành công → {@link PaymentRefundSucceededEvent} phát đồng bộ trong tx ghi kết quả; support hoàn tất yêu cầu cùng tx.</li>
 * </ul>
 */
@Component
public class RefundPaymentFacade {

    private static final Logger log = LoggerFactory.getLogger(RefundPaymentFacade.class);
    private static final List<PaymentStatus> PAID = List.of(PaymentStatus.SUCCESS, PaymentStatus.PARTIALLY_REFUNDED,
            PaymentStatus.REFUNDED);

    /** Mã {@code querydr} nói chắc là chưa hoàn. */
    private static final Set<String> NOT_REFUNDED = Set.of("00", "09");
    /** Lỗi không cho biết VNPay đã hoàn hay chưa. */
    private static final Set<String> UNCERTAIN = Set.of("NETWORK", "ERROR", "97", "null");

    /**
     * @param paymentMethod {@code VNPAY | VIETQR | COD} của đơn
     */
    public record OpenCommand(long refundRequestId, long orderId, String orderCode, Long checkoutSessionId,
                              String paymentMethod, long amount) {
    }

    /** Lệnh hoàn nhìn từ support / Admin (API 11.4 khối {@code refund}). */
    public record RefundView(long id, Long refundRequestId, String method, String status, long amount,
                             String gatewayRefundId, String originalTransactionId, String bankReference,
                             String failureReason, int attempts, OffsetDateTime createdAt, OffsetDateTime completedAt,
                             String purpose) {

        public boolean manual() {
            return PaymentRefundMethod.MANUAL_TRANSFER.name().equals(method);
        }
    }

    private final PaymentRefundRepository refunds;
    private final PaymentTransactionRepository transactions;
    private final VnpayRefundGateway gateway;
    private final ApplicationEventPublisher events;
    private final AdminInboxFacade staff;
    private final ObjectMapper json;
    private final Clock clock;
    private final TransactionTemplate newTx;
    private final LedgerPoster ledger;

    public RefundPaymentFacade(PaymentRefundRepository refunds, PaymentTransactionRepository transactions,
                               VnpayRefundGateway gateway, ApplicationEventPublisher events, AdminInboxFacade staff,
                               ObjectMapper json, Clock clock, PlatformTransactionManager txManager, LedgerPoster ledger) {
        this.ledger = ledger;
        this.refunds = refunds;
        this.transactions = transactions;
        this.gateway = gateway;
        this.events = events;
        this.staff = staff;
        this.json = json;
        this.clock = clock;
        this.newTx = new TransactionTemplate(txManager);
        this.newTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /**
     * Tạo lệnh hoàn {@code PENDING} (idempotent theo yêu cầu). Đơn VNPay / VietQR gắn giao dịch gốc của phiên; số tiền vượt
     * phần còn hoàn được của giao dịch → {@code 422 GNE-SUP-4222} (một giao dịch có thể trả cho nhiều đơn con — N2).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public RefundView open(OpenCommand c) {
        Optional<PaymentRefund> existing = refunds.findByRefundRequestId(c.refundRequestId());
        if (existing.isPresent()) {
            return view(existing.get());
        }
        if (c.amount() <= 0) {
            throw new IllegalArgumentException("Số tiền hoàn phải > 0");
        }
        Long txId = null;
        if (!"COD".equals(c.paymentMethod())) {
            PaymentTransaction tx = paidTransaction(c.checkoutSessionId())
                    .orElseThrow(() -> new IllegalStateException("Đơn " + c.orderCode() + " không có giao dịch đã trả"));
            if (BigDecimal.valueOf(c.amount()).compareTo(tx.refundableAmount()) > 0) {
                throw new BusinessException(ErrorCode.REFUND_QUANTITY_EXCEEDED,
                        "Số tiền hoàn vượt phần còn hoàn được của giao dịch " + tx.paymentCode() + ".");
            }
            txId = tx.getId();
        }
        PaymentRefundMethod method = "VNPAY".equals(c.paymentMethod()) ? PaymentRefundMethod.VNPAY_API
                : PaymentRefundMethod.MANUAL_TRANSFER;
        PaymentRefund pr = refunds.save(PaymentRefund.builder().paymentTransactionId(txId)
                .refundRequestId(c.refundRequestId()).amount(BigDecimal.valueOf(c.amount()))
                .status(PaymentRefundStatus.PENDING).method(method).build());
        return view(pr);
    }

    /**
     * Gọi API hoàn VNPay cho lệnh {@code PENDING} (lần đầu / sau {@link #retry}). Gọi NGOÀI transaction — người gọi là
     * listener {@code AFTER_COMMIT} hoặc controller. Lệnh không phải VNPay / không còn chờ → trả nguyên trạng.
     */
    public RefundView executeGateway(long paymentRefundId) {
        Attempt attempt = newTx.execute(s -> {
            PaymentRefund pr = refunds.lockById(paymentRefundId).orElseThrow();
            if (pr.getStatus() != PaymentRefundStatus.PENDING || pr.isManual()) {
                return new Attempt(null, view(pr));
            }
            PaymentTransaction tx = transactions.findById(pr.getPaymentTransactionId()).orElseThrow();
            String requestId = "RF" + pr.getId() + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
            pr.startAttempt(requestId);
            refunds.save(pr);
            boolean full = pr.getAmount().compareTo(tx.refundableAmount()) == 0
                    && tx.getRefundedAmount().signum() == 0;
            VnpayRefundGateway.RefundCall call = new VnpayRefundGateway.RefundCall(requestId, tx.paymentCode(),
                    transactionNo(tx), payDate(tx), pr.getAmount().longValueExact(), full,
                    "Hoan tien " + pr.transferCode(), "genie-system", null);
            return new Attempt(call, null);
        });
        if (attempt == null || attempt.call() == null) {
            return attempt == null ? view(paymentRefundId) : attempt.done();
        }
        VnpayRefundGateway.Outcome outcome;
        try {
            outcome = gateway.refund(attempt.call());
        } catch (RuntimeException e) {
            outcome = VnpayRefundGateway.Outcome.failed("ERROR", e.getMessage());
        }
        VnpayRefundGateway.Outcome result = outcome;
        return newTx.execute(s -> applyOutcome(paymentRefundId, result));
    }

    /** Thử lại lệnh VNPay {@code FAILED} (API 11.4 🔁) — trạng thái khác → {@code 409 GNE-SUP-4093}. */
    public RefundView retry(long paymentRefundId) {
        newTx.executeWithoutResult(s -> {
            PaymentRefund pr = refunds.lockById(paymentRefundId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.REFUND_NOT_FOUND));
            if (pr.isManual() || pr.getStatus() != PaymentRefundStatus.FAILED) {
                throw new BusinessException(ErrorCode.REFUND_INVALID_STEP,
                        "Chỉ thử lại lệnh hoàn VNPay đang thất bại.");
            }
            pr.setStatus(PaymentRefundStatus.PENDING);
            refunds.save(pr);
        });
        return executeGateway(paymentRefundId);
    }

    /** Hỏi lại VNPay ({@code querydr}) — cổng báo đã hoàn → ghi nhận như thành công; chuyển khoản tay → trả nguyên trạng. */
    public RefundView sync(long paymentRefundId) {
        RefundView current = view(paymentRefundId);
        if (current.manual() || PaymentRefundStatus.SUCCESS.name().equals(current.status())) {
            return current;
        }
        VnpayRefundGateway.Outcome outcome = query(paymentRefundId);
        if (outcome.result() != VnpayRefundGateway.Result.SUCCESS || belongsToAnother(paymentRefundId, outcome)) {
            return current;
        }
        return newTx.execute(s -> applyOutcome(paymentRefundId, outcome));
    }

    /**
     * Trước khi chuyển sang chuyển khoản tay: hỏi VNPay để chắc tiền <b>chưa</b> hoàn, tránh trả khách hai lần. VNPay báo đã hoàn
     * → ghi nhận luôn và trả lệnh {@code SUCCESS} (không cần chuyển nữa); đang xử lý → {@code 409 GNE-SUP-4093}; không hỏi được
     * → {@code 409 GNE-SUP-4094}, trừ khi nhân viên đã tự kiểm trên cổng VNPay. Gọi ngoài transaction.
     *
     * @param checkedByStaff nhân viên xác nhận đã xem trên cổng VNPay là chưa hoàn; chỉ có tác dụng khi hỏi không ra, không
     *                       bao giờ lấn át câu trả lời của VNPay
     */
    public RefundView confirmNotRefunded(long paymentRefundId, boolean checkedByStaff) {
        RefundView current = view(paymentRefundId);
        if (current.manual() || !PaymentRefundStatus.FAILED.name().equals(current.status())) {
            throw notSwitchable();
        }
        VnpayRefundGateway.Outcome o = query(paymentRefundId);
        boolean others = o.result() == VnpayRefundGateway.Result.SUCCESS && belongsToAnother(paymentRefundId, o);
        if (o.result() == VnpayRefundGateway.Result.SUCCESS && !others) {
            return newTx.execute(s -> applyOutcome(paymentRefundId, o));
        }
        // "00" = giao dịch gốc vẫn là thanh toán, chưa có hoàn; "09" = VNPay từ chối hoàn. Lần hoàn thấy được là của đơn khác
        // thì chỉ tin khi chính VNPay (không phải lỗi mạng / chữ ký) đã từ chối lệnh này.
        boolean refused = o.result() == VnpayRefundGateway.Result.FAILED && NOT_REFUNDED.contains(o.code());
        if (refused || (others && rejectedByGateway(current.failureReason()))) {
            return current;
        }
        if (o.result() == VnpayRefundGateway.Result.PENDING) {
            throw new BusinessException(ErrorCode.REFUND_INVALID_STEP,
                    "VNPay đang xử lý lệnh hoàn này. Chờ có kết quả rồi hãy chuyển khoản tay.");
        }
        if (!checkedByStaff) {
            throw new BusinessException(ErrorCode.REFUND_GATEWAY_UNVERIFIED);
        }
        return current;
    }

    /** Đổi lệnh VNPay {@code FAILED} thành {@code MANUAL_TRANSFER} — chỉ gọi sau {@link #confirmNotRefunded}. */
    @Transactional(propagation = Propagation.MANDATORY)
    public RefundView switchToManual(long paymentRefundId) {
        PaymentRefund pr = refunds.lockById(paymentRefundId)
                .orElseThrow(() -> new BusinessException(ErrorCode.REFUND_NOT_FOUND));
        if (pr.isManual() || pr.getStatus() != PaymentRefundStatus.FAILED) {
            throw notSwitchable();
        }
        pr.setMethod(PaymentRefundMethod.MANUAL_TRANSFER);
        pr.setStatus(PaymentRefundStatus.PENDING);
        return view(refunds.save(pr));
    }

    private static BusinessException notSwitchable() {
        return new BusinessException(ErrorCode.REFUND_INVALID_STEP,
                "Chỉ chuyển sang chuyển khoản khi lệnh hoàn VNPay đang thất bại.");
    }

    private static boolean rejectedByGateway(String failureReason) {
        String code = failureReason == null ? "" : failureReason.split(" ", 2)[0];
        return !code.isEmpty() && !UNCERTAIN.contains(code);
    }

    private boolean belongsToAnother(long paymentRefundId, VnpayRefundGateway.Outcome o) {
        return o.gatewayRefundId() != null && refunds.existsByGatewayRefundIdAndIdNot(o.gatewayRefundId(), paymentRefundId);
    }

    /** {@code querydr}; lỗi khi gọi → {@code FAILED / ERROR}. */
    private VnpayRefundGateway.Outcome query(long paymentRefundId) {
        VnpayRefundGateway.QueryCall call = newTx.execute(s -> {
            PaymentRefund pr = refunds.findById(paymentRefundId).orElseThrow();
            PaymentTransaction tx = transactions.findById(pr.getPaymentTransactionId()).orElseThrow();
            return new VnpayRefundGateway.QueryCall("QR" + pr.getId() + "-" + UUID.randomUUID().toString()
                    .replace("-", "").substring(0, 12), tx.paymentCode(), payDate(tx),
                    "Truy van hoan tien " + pr.transferCode(), null);
        });
        try {
            return gateway.query(call);
        } catch (RuntimeException e) {
            return VnpayRefundGateway.Outcome.failed("ERROR", e.getMessage());
        }
    }

    /**
     * Staff xác nhận đã chuyển khoản tay (API 11.4 {@code mark-transferred}) cho lệnh {@code MANUAL_TRANSFER} còn chờ.
     * Đã thành công (SePay khớp trước) → trả nguyên trạng (idempotent).
     */
    @Transactional
    public RefundView confirmManual(long paymentRefundId, String bankReference) {
        PaymentRefund pr = refunds.lockById(paymentRefundId)
                .orElseThrow(() -> new BusinessException(ErrorCode.REFUND_NOT_FOUND));
        if (pr.getStatus() == PaymentRefundStatus.SUCCESS) {
            return view(pr);
        }
        if (!pr.isManual()) {
            throw new BusinessException(ErrorCode.REFUND_INVALID_STEP, "Lệnh hoàn VNPay không xác nhận tay được.");
        }
        String ref = bankReference == null || bankReference.isBlank() ? null : bankReference.strip();
        succeed(pr, null, ref, OffsetDateTime.now(clock));
        return view(pr);
    }

    /**
     * Ghi nhận hoàn thành công (transaction của người gọi): lệnh {@code SUCCESS}, cộng {@code refunded_amount} của giao dịch
     * gốc, phát {@link PaymentRefundSucceededEvent} để support hoàn tất yêu cầu trong cùng transaction.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void succeed(PaymentRefund pr, String gatewayRefundId, String bankReference, OffsetDateTime now) {
        pr.markSuccess(gatewayRefundId, bankReference, now);
        refunds.save(pr);
        if (pr.getPaymentTransactionId() != null) {
            PaymentTransaction tx = transactions.lockById(pr.getPaymentTransactionId()).orElseThrow();
            tx.recordRefund(pr.getAmount());
            transactions.save(tx);
        }
        if (pr.isCustomerRefund()) {
            // trả trùng / trả trễ (V44 — policy 9.4): không có yêu cầu trả hàng → tất toán nợ phải hoàn khách ngay tại đây
            ledger.post(LedgerGroup.of(pr.transferCode())
                    .debit(FinancialEventType.REFUND, LedgerAccount.CUSTOMER_REFUND_PAYABLE, pr.getAmount())
                    .credit(FinancialEventType.REFUND, pr.isManual() ? LedgerAccount.BANK : LedgerAccount.GATEWAY_CLEARING,
                            pr.getAmount()).build());
            return;
        }
        events.publishEvent(new PaymentRefundSucceededEvent(pr.getId(), pr.getRefundRequestId(),
                pr.getAmount().longValueExact(), pr.getMethod().name(), gatewayRefundId, bankReference, now));
    }

    @Transactional(readOnly = true)
    public Optional<RefundView> ofRequest(long refundRequestId) {
        return refunds.findByRefundRequestId(refundRequestId).map(this::view);
    }

    @Transactional(readOnly = true)
    public RefundView view(long paymentRefundId) {
        return refunds.findById(paymentRefundId).map(this::view)
                .orElseThrow(() -> new BusinessException(ErrorCode.REFUND_NOT_FOUND));
    }

    // ===== nội bộ =====

    private record Attempt(VnpayRefundGateway.RefundCall call, RefundView done) {
    }

    private RefundView applyOutcome(long paymentRefundId, VnpayRefundGateway.Outcome outcome) {
        PaymentRefund pr = refunds.lockById(paymentRefundId).orElseThrow();
        if (pr.getStatus() == PaymentRefundStatus.SUCCESS) {
            return view(pr);
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        switch (outcome.result()) {
            case SUCCESS -> succeed(pr, outcome.gatewayRefundId(), null, now);
            case PENDING -> log.info("Lệnh hoàn {} VNPay đang xử lý ({})", pr.getId(), outcome.code());
            case FAILED -> {
                pr.markFailed(outcome.code() + (outcome.message() == null ? "" : " — " + outcome.message()));
                refunds.save(pr);
                staff.raise(StaffAlertKind.SYSTEM_ALERT, "Hoàn tiền VNPay thất bại",
                        "Lệnh hoàn " + pr.transferCode() + " (" + pr.getAmount().toPlainString()
                                + "đ) bị VNPay từ chối: " + pr.getFailureReason()
                                + ". Đồng bộ trạng thái hoặc thử lại ở màn Trả hàng & Hoàn tiền.", "/admin/refunds");
            }
        }
        return view(pr);
    }

    /**
     * Giao dịch đã nạp ký quỹ của phiên (plan sửa sổ cái L05.05): bỏ các giao dịch trả trùng / trả trễ (đã có lệnh hoàn riêng),
     * lấy giao dịch đã trả <b>đầu tiên</b> còn lại — phiên có trả trùng thì không hoàn nhầm vào giao dịch trùng.
     */
    private Optional<PaymentTransaction> paidTransaction(Long sessionId) {
        if (sessionId == null) {
            return Optional.empty();
        }
        return transactions.findByCheckoutSessionIdAndStatusIn(sessionId, PAID).stream()
                .filter(tx -> !refunds.existsBySourcePaymentTransactionId(tx.getId()))
                .min(java.util.Comparator.comparing(PaymentTransaction::getId));
    }

    /** {@code gateway_transaction_id} lưu dạng {@code VNPAY:<vnp_TransactionNo>} (plan C3). */
    private static String transactionNo(PaymentTransaction tx) {
        String id = tx.getGatewayTransactionId();
        return id == null ? "" : id.substring(id.indexOf(':') + 1);
    }

    /** {@code vnp_PayDate} trong JSON IPN đã lưu; thiếu → ngày tạo giao dịch theo giờ Việt Nam. */
    private String payDate(PaymentTransaction tx) {
        try {
            JsonNode node = tx.getWebhookPayload() == null ? null : json.readTree(tx.getWebhookPayload());
            if (node != null && node.hasNonNull("vnp_PayDate")) {
                return node.get("vnp_PayDate").asText();
            }
        } catch (Exception ignored) {
            // payload không phải JSON IPN — dùng ngày tạo
        }
        return tx.getCreatedAt().atZoneSameInstant(java.time.ZoneId.of("Asia/Ho_Chi_Minh"))
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
    }

    private RefundView view(PaymentRefund pr) {
        String original = null;
        if (pr.getPaymentTransactionId() != null) {
            original = transactions.findById(pr.getPaymentTransactionId())
                    .map(t -> t.getGatewayTransactionId() == null ? t.paymentCode() : transactionNo(t)).orElse(null);
        }
        return new RefundView(pr.getId(), pr.getRefundRequestId(), pr.getMethod().name(), pr.getStatus().name(),
                pr.getAmount().longValueExact(), pr.getGatewayRefundId(), original, pr.getBankReference(),
                pr.getFailureReason(), pr.getAttempts() == null ? 0 : pr.getAttempts(), pr.getCreatedAt(),
                pr.getCompletedAt(), pr.getPurpose().name());
    }
}
