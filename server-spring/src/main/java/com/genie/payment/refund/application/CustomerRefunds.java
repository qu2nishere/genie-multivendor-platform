// Lệnh hoàn khoản khách trả trùng / trả sau khi phiên đã hủy (UC-SUP-04 ngoại lệ 1f; policy 9.4; plan sửa sổ cái L05)
package com.genie.payment.refund.application;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.notification.admin.application.AdminInboxFacade;
import com.genie.notification.admin.application.StaffAlertKind;
import com.genie.notification.inbox.application.NotificationCommand;
import com.genie.notification.inbox.application.NotificationFacade;
import com.genie.notification.inbox.application.NotificationKind;
import com.genie.notification.inbox.application.NotificationLink;
import com.genie.common.domain.PaymentMethod;
import com.genie.payment.vnpay.domain.PaymentRefund;
import com.genie.payment.vnpay.domain.PaymentRefundMethod;
import com.genie.payment.vnpay.domain.PaymentRefundPurpose;
import com.genie.payment.vnpay.domain.PaymentRefundRepository;
import com.genie.payment.vnpay.domain.PaymentRefundStatus;
import com.genie.payment.vnpay.domain.PaymentTransaction;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Tiền về nhưng không có đơn hợp lệ (S7): mở lệnh hoàn ngay trong transaction ghi nợ {@code CUSTOMER_REFUND_PAYABLE}.
 * VNPay → gọi API hoàn sau commit; VietQR → chờ khách nhập tài khoản rồi nhân viên chuyển khoản {@code TRDP{id}} (SePay tự
 * xác nhận). Hoàn xong: Nợ {@code CUSTOMER_REFUND_PAYABLE} / Có kênh tiền ra ({@link RefundPaymentFacade#succeed}).
 */
@Component
public class CustomerRefunds {

    private static final Logger log = LoggerFactory.getLogger(CustomerRefunds.class);

    /** Lệnh VNPay cần gọi cổng sau commit. */
    record GatewayDue(long paymentRefundId) {
    }

    /** Một lệnh nhìn từ khách / Admin. {@code account} chỉ có bản rõ khi người gọi là nhân viên. */
    public record View(long id, String code, String purpose, String method, String status, long amount, Long customerId,
                       String sourcePaymentCode, boolean needsAccount, String accountMasked, boolean autoExecute,
                       String failureReason, OffsetDateTime createdAt, OffsetDateTime completedAt,
                       CustomerPayoutAccounts.Account account) {
    }

    public record Rows(List<View> items, long total) {
    }

    private final PaymentRefundRepository refunds;
    private final RefundPaymentFacade facade;
    private final CustomerPayoutAccounts accounts;
    private final NotificationFacade notifications;
    private final AdminInboxFacade staff;
    private final ApplicationEventPublisher events;

    public CustomerRefunds(PaymentRefundRepository refunds, RefundPaymentFacade facade, CustomerPayoutAccounts accounts,
                           NotificationFacade notifications, AdminInboxFacade staff, ApplicationEventPublisher events) {
        this.refunds = refunds;
        this.facade = facade;
        this.accounts = accounts;
        this.notifications = notifications;
        this.staff = staff;
        this.events = events;
    }

    /** Mở lệnh cho giao dịch trả trùng / trả trễ (idempotent theo giao dịch — IPN / webhook gửi lại không mở hai lệnh). */
    @Transactional(propagation = Propagation.MANDATORY)
    public View openFor(PaymentTransaction tx, PaymentRefundPurpose purpose, long customerId) {
        PaymentRefund existing = refunds.findBySourcePaymentTransactionId(tx.getId()).orElse(null);
        if (existing != null) {
            return view(existing, false);
        }
        boolean vnpay = tx.getPaymentMethod() == PaymentMethod.VNPAY;
        PaymentRefund pr;
        try {
            pr = refunds.saveAndFlush(PaymentRefund.builder().paymentTransactionId(tx.getId())
                    .sourcePaymentTransactionId(tx.getId()).customerId(customerId).amount(tx.getAmount())
                    .status(PaymentRefundStatus.PENDING)
                    .method(vnpay ? PaymentRefundMethod.VNPAY_API : PaymentRefundMethod.MANUAL_TRANSFER)
                    .purpose(purpose).autoExecute(true).build());
        } catch (DataIntegrityViolationException e) {
            return refunds.findBySourcePaymentTransactionId(tx.getId()).map(x -> view(x, false)).orElseThrow(() -> e);
        }
        String why = purpose == PaymentRefundPurpose.DUPLICATE_PAYMENT ? "thanh toán trùng" : "thanh toán vào mã cũ hoặc đơn đã hủy";
        if (vnpay) {
            events.publishEvent(new GatewayDue(pr.getId()));
            notify(customerId, "Genie đang hoàn khoản " + why, "Khoản " + tx.getAmount().toPlainString()
                    + "₫ (giao dịch " + tx.paymentCode() + ") được hoàn về nguồn thanh toán VNPay.");
        } else {
            notify(customerId, "Nhập tài khoản để nhận lại khoản " + why, "Khoản " + tx.getAmount().toPlainString()
                    + "₫ (giao dịch " + tx.paymentCode() + ") sẽ được Genie chuyển khoản lại. Vào Đơn mua để nhập tài khoản.");
        }
        return view(pr, false);
    }

    /** Gọi cổng sau commit; lỗi không làm hỏng ghi nhận thanh toán (job đồng bộ VNPay thử lại — L02.05). */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void dispatch(GatewayDue due) {
        try {
            facade.executeGateway(due.paymentRefundId());
        } catch (RuntimeException e) {
            log.error("Gọi VNPay hoàn lệnh trả trùng {} lỗi: {}", due.paymentRefundId(), e.toString());
        }
    }

    @Transactional(readOnly = true)
    public List<View> mine(long userId) {
        return refunds.findByCustomerIdAndPurposeNotOrderByIdDesc(userId, PaymentRefundPurpose.REFUND_REQUEST).stream()
                .map(r -> view(r, false)).toList();
    }

    /** Khách nhập tài khoản nhận tiền — chỉ chủ khoản tiền (người khác → {@code 404}), lệnh chuyển khoản còn chờ. */
    @Transactional
    public View saveAccount(long userId, long id, String bankCode, String accountNumber, String accountHolder) {
        PaymentRefund pr = refunds.lockById(id).filter(r -> r.isCustomerRefund() && Long.valueOf(userId).equals(r.getCustomerId()))
                .orElseThrow(() -> new BusinessException(ErrorCode.REFUND_NOT_FOUND));
        if (!pr.isManual() || pr.getStatus() != PaymentRefundStatus.PENDING) {
            throw new BusinessException(ErrorCode.REFUND_INVALID_STEP, "Khoản này không cần nhập tài khoản.");
        }
        CustomerPayoutAccounts.Account a = accounts.validate(bankCode, accountNumber, accountHolder);
        pr.setPayoutAccountEncrypted(accounts.encrypt(a));
        pr.setPayoutAccountMasked(a.masked());
        refunds.save(pr);
        staff.raise(StaffAlertKind.SYSTEM_ALERT, "Chờ chuyển khoản hoàn " + pr.transferCode(),
                "Khách đã nhập tài khoản " + a.masked() + ". Chuyển " + pr.getAmount().toPlainString() + "₫, nội dung "
                        + pr.transferCode() + ". SePay sẽ tự xác nhận khi tiền ra.", "/admin/refunds");
        return view(pr, false);
    }

    @Transactional(readOnly = true)
    public Rows list(String purpose, String status, int page, int size) {
        PaymentRefundPurpose p = purpose == null || purpose.isBlank() ? null
                : parse(PaymentRefundPurpose.class, purpose);
        PaymentRefundStatus s = status == null || status.isBlank() ? null : parse(PaymentRefundStatus.class, status);
        Page<PaymentRefund> rows = refunds.searchCustomerRefunds(p, s,
                PageRequest.of(Math.max(page, 1) - 1, Math.min(Math.max(size, 1), 100)));
        return new Rows(rows.getContent().stream().map(r -> view(r, true)).toList(), rows.getTotalElements());
    }

    /**
     * Nhân viên bấm hoàn lệnh VNPay tạo cho dữ liệu cũ ({@code auto_execute = false}, S7) hoặc gọi lại lệnh chưa gọi được.
     * Gọi cổng ngoài transaction.
     */
    public View execute(long id) {
        PaymentRefund pr = refunds.findById(id).filter(PaymentRefund::isCustomerRefund)
                .orElseThrow(() -> new BusinessException(ErrorCode.REFUND_NOT_FOUND));
        if (pr.isManual() || pr.getStatus() != PaymentRefundStatus.PENDING) {
            throw new BusinessException(ErrorCode.REFUND_INVALID_STEP, "Chỉ gọi hoàn cho lệnh VNPay đang chờ.");
        }
        refunds.markAutoExecute(id);
        facade.executeGateway(id);
        return view(refunds.findById(id).orElseThrow(), true);
    }

    /** Nhân viên xác nhận đã chuyển khoản tay (SePay {@code TRDP…} cũng tự xác nhận). */
    public View markTransferred(long id, String bankReference) {
        refunds.findById(id).filter(PaymentRefund::isCustomerRefund)
                .orElseThrow(() -> new BusinessException(ErrorCode.REFUND_NOT_FOUND));
        facade.confirmManual(id, bankReference);
        return view(refunds.findById(id).orElseThrow(), true);
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String raw) {
        try {
            return Enum.valueOf(type, raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "Giá trị lọc không hợp lệ: " + raw);
        }
    }

    private View view(PaymentRefund r, boolean staffView) {
        return new View(r.getId(), r.transferCode(), r.getPurpose().name(), r.getMethod().name(), r.getStatus().name(),
                r.getAmount().longValueExact(), r.getCustomerId(),
                r.getSourcePaymentTransactionId() == null ? null : PaymentTransaction.CODE_PREFIX + r.getSourcePaymentTransactionId(),
                r.isManual() && r.getStatus() == PaymentRefundStatus.PENDING && r.getPayoutAccountEncrypted() == null,
                r.getPayoutAccountMasked(), Boolean.TRUE.equals(r.getAutoExecute()), r.getFailureReason(), r.getCreatedAt(),
                r.getCompletedAt(), staffView ? accounts.decrypt(r.getPayoutAccountEncrypted()).orElse(null) : null);
    }

    private void notify(long userId, String title, String detail) {
        notifications.send(NotificationCommand.of(userId, NotificationKind.REFUND_PROCESSED, title, detail,
                NotificationLink.of(NotificationLink.ORDER)));
    }
}
