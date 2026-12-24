// Đường thanh toán thành công dùng chung VNPay IPN và webhook SePay (UC-PAY-03 b7, UC-PAY-05; plan C3 D4, D10, E05.04)
package com.genie.payment.vnpay.application;

import com.genie.notification.admin.application.AdminInboxFacade;
import com.genie.notification.admin.application.StaffAlertKind;
import com.genie.order.checkout.application.OrderMoney;
import com.genie.order.checkout.application.OrderPaymentFacade;
import com.genie.order.checkout.application.OrderPaymentFacade.SessionPaid;
import com.genie.payment.escrow.application.EscrowFacade;
import com.genie.payment.escrow.application.EscrowFacade.OnlineChannel;
import com.genie.payment.event.PaymentSucceededEvent;
import com.genie.payment.ledger.application.LedgerGroup;
import com.genie.payment.ledger.application.LedgerPoster;
import com.genie.payment.ledger.domain.FinancialEventType;
import com.genie.payment.ledger.domain.LedgerAccount;
import com.genie.payment.refund.application.CustomerRefunds;
import com.genie.payment.vnpay.domain.PaymentRefundPurpose;
import com.genie.payment.vnpay.domain.PaymentTransaction;
import com.genie.payment.vnpay.domain.PaymentTransactionRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Người gọi đã khóa dòng giao dịch và kiểm nó còn {@code PENDING}. Một transaction: đơn {@code PAID} + trừ tồn cứng + phiên
 * {@code COMPLETED} (order) → giao dịch {@code SUCCESS} → ký quỹ {@code HELD} + bút toán {@code ESCROW_IN}.
 * Tiền về nhưng phiên đã xong bằng giao dịch khác / đơn đã tự hủy → vẫn ghi nhận đã nhận tiền, ghi nợ phải hoàn khách
 * ({@code CUSTOMER_REFUND_PAYABLE}) và báo Admin hoàn tay (máy trạng thái không cho đơn đã hủy sống lại).
 */
@Component
public class PaymentSuccessHandler {

    public enum Outcome { PAID, ALREADY_COMPLETED, LATE }

    private final OrderPaymentFacade orders;
    private final EscrowFacade escrow;
    private final LedgerPoster ledger;
    private final PaymentTransactionRepository transactions;
    private final AdminInboxFacade alerts;
    private final ApplicationEventPublisher events;
    private final CustomerRefunds customerRefunds;

    public PaymentSuccessHandler(OrderPaymentFacade orders, EscrowFacade escrow, LedgerPoster ledger,
                                 PaymentTransactionRepository transactions, AdminInboxFacade alerts,
                                 ApplicationEventPublisher events, CustomerRefunds customerRefunds) {
        this.customerRefunds = customerRefunds;
        this.orders = orders;
        this.escrow = escrow;
        this.ledger = ledger;
        this.transactions = transactions;
        this.alerts = alerts;
        this.events = events;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Outcome onPaid(PaymentTransaction tx, String gatewayTxId, String payload, OnlineChannel channel,
                          OffsetDateTime now) {
        long sessionId = tx.getCheckoutSessionId();
        SessionPaid r = orders.markSessionPaid(sessionId, now);
        tx.markSuccess(gatewayTxId, payload);
        transactions.save(tx);
        switch (r.result()) {
            case PAID -> {
                escrow.holdOnline(r.orders(), channel, tx.paymentCode(), now);
                events.publishEvent(new PaymentSucceededEvent(sessionId, orders.session(sessionId)
                        .map(OrderPaymentFacade.SessionInfo::code).orElse(null), r.userId(), tx.getPaymentMethod().name(),
                        tx.paymentCode(), tx.getAmount().longValueExact(), r.orders().stream()
                        .map(m -> new PaymentSucceededEvent.PaidOrder(m.orderId(), m.orderCode(), m.vendorUserId(),
                                m.grandTotal())).toList()));
                return Outcome.PAID;
            }
            case ALREADY_COMPLETED -> {
                owe(tx, channel, PaymentRefundPurpose.DUPLICATE_PAYMENT, r.userId());
                alerts.raise(StaffAlertKind.SYSTEM_ALERT, "Khách thanh toán trùng — cần hoàn tiền",
                        "Giao dịch " + tx.paymentCode() + " (" + tx.getAmount().toPlainString() + "₫) thành công cho phiên #"
                                + sessionId + " đã được thanh toán trước đó. Hệ thống đã mở lệnh hoàn (TRDP).",
                        "/admin/finance");
                return Outcome.ALREADY_COMPLETED;
            }
            default -> {
                owe(tx, channel, PaymentRefundPurpose.LATE_PAYMENT, r.userId());
                alerts.raise(StaffAlertKind.SYSTEM_ALERT, "Tiền về sau khi đơn đã tự hủy — cần hoàn tiền",
                        "Giao dịch " + tx.paymentCode() + " (" + tx.getAmount().toPlainString() + "₫) của phiên #" + sessionId
                                + " tới sau khi phiên hết hạn và đơn đã tự hủy (" + orderCodes(r) + "). Hệ thống đã mở lệnh hoàn (TRDP).",
                        "/admin/finance");
                return Outcome.LATE;
            }
        }
    }

    /**
     * Tiền chuyển khoản vào mã VietQR không còn chờ: quét lại mã đã trả, hoặc trả vào mã cũ sau khi đổi cách trả / hủy đơn.
     * Ghi thành giao dịch riêng rồi mở lệnh hoàn đúng số vừa nhận (policy 9.4).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public PaymentTransaction onExtraTransfer(PaymentTransaction original, BigDecimal received, String gatewayTxId,
                                              String payload) {
        PaymentTransaction extra = transactions.saveAndFlush(PaymentTransaction.extraFor(original, received));
        refundWithoutOrder(extra, gatewayTxId, payload, OnlineChannel.VIETQR, original.paymentCode());
        return extra;
    }

    /**
     * VNPay báo đã thu tiền cho giao dịch đã bị thay thế hoặc hủy. Không gán cho đơn vì đơn đã đổi cách trả (hoàn tiền sau này
     * đi theo cách trả ghi trên đơn); hoàn lại đúng giao dịch đó.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void onSuperseded(PaymentTransaction tx, String gatewayTxId, String payload) {
        refundWithoutOrder(tx, gatewayTxId, payload, OnlineChannel.VNPAY, tx.paymentCode());
    }

    private void refundWithoutOrder(PaymentTransaction tx, String gatewayTxId, String payload, OnlineChannel channel,
                                    String paidCode) {
        long sessionId = tx.getCheckoutSessionId();
        OrderPaymentFacade.SessionInfo s = orders.session(sessionId)
                .orElseThrow(() -> new IllegalStateException("Không có phiên checkout " + sessionId));
        tx.markSuccess(gatewayTxId, payload);
        transactions.save(tx);
        owe(tx, channel, "COMPLETED".equals(s.status()) ? PaymentRefundPurpose.DUPLICATE_PAYMENT
                : PaymentRefundPurpose.LATE_PAYMENT, s.userId());
        alerts.raise(StaffAlertKind.SYSTEM_ALERT, "Khách trả vào mã không còn chờ — cần hoàn tiền",
                "Khách trả " + tx.getAmount().toPlainString() + "₫ vào mã " + paidCode + " của phiên #" + sessionId
                        + ". Hệ thống đã mở lệnh hoàn (TRDP) cho giao dịch " + tx.paymentCode() + ".", "/admin/finance");
    }

    /**
     * Đã nhận tiền nhưng không có đơn hợp lệ: Nợ kênh tiền vào / Có nợ phải hoàn khách, và mở lệnh hoàn cùng transaction
     * (plan sửa sổ cái L05.02) để tài khoản {@code CUSTOMER_REFUND_PAYABLE} về 0 khi tiền ra.
     */
    private void owe(PaymentTransaction tx, OnlineChannel channel, PaymentRefundPurpose purpose, long customerId) {
        ledger.post(LedgerGroup.of(tx.paymentCode())
                .debit(FinancialEventType.ESCROW_IN, channel.account(), tx.getAmount())
                .credit(FinancialEventType.REFUND, LedgerAccount.CUSTOMER_REFUND_PAYABLE, tx.getAmount())
                .build());
        customerRefunds.openFor(tx, purpose, customerId);
    }

    private static String orderCodes(SessionPaid r) {
        return String.join(", ", r.orders().stream().map(OrderMoney::orderCode).toList());
    }
}
