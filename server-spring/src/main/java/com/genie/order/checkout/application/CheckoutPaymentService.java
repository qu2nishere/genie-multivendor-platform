// Thanh toán lại / đổi phương thức cho phiên đang chờ (API 6.12; UC-PAY-01 luồng thay thế; plan C3 D6, E05.05)
package com.genie.order.checkout.application;

import com.genie.common.domain.PaymentMethod;
import com.genie.common.domain.PaymentStatus;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import com.genie.common.idempotency.IdempotencyStore;
import com.genie.order.checkout.domain.CheckoutSession;
import com.genie.order.checkout.domain.CheckoutSessionRepository;
import com.genie.order.checkout.domain.SessionStatus;
import com.genie.order.checkout.event.CheckoutCreatedEvent;
import com.genie.order.order.domain.Order;
import com.genie.order.order.domain.OrderRepository;
import com.genie.order.reservation.application.ReservationService;
import com.genie.order.reservation.domain.StockReservationRepository;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * {@code POST /me/checkout-sessions/{id}/payments} 🔁. Phiên của người gọi ({@code 404 GNE-PAY-4041}), còn chờ thanh toán
 * ({@code 409 GNE-PAY-4094}), chưa quá giữ chỗ ({@code 409 GNE-INV-4093}), đủ mức tối thiểu
 * của phương thức ({@code 422 GNE-PAY-4221}). Online → giao dịch cũ đang chờ bị hủy, tạo giao dịch
 * mới (mã {@code TR} mới). COD → mọi đơn con đổi sang COD, chốt tồn kho, phiên {@code COMPLETED}, phát lại
 * {@link CheckoutCreatedEvent} (COD) để ký quỹ {@code PENDING_FUNDING} + thông báo shop như đơn COD mới.
 */
@Service
public class CheckoutPaymentService {

    static final String IDEM_SCOPE = "checkout-payment";

    private final CheckoutSessionRepository sessions;
    private final OrderRepository orders;
    private final StockReservationRepository reservations;
    private final ReservationService reservationService;
    private final PaymentInitiator payments;
    private final PaymentMethodPolicy methodPolicy;
    private final IdempotencyStore idempotency;
    private final CheckoutService checkout;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final TransactionTemplate tx;

    public CheckoutPaymentService(CheckoutSessionRepository sessions, OrderRepository orders,
                                  StockReservationRepository reservations, ReservationService reservationService,
                                  PaymentInitiator payments, PaymentMethodPolicy methodPolicy, IdempotencyStore idempotency, CheckoutService checkout,
                                  ApplicationEventPublisher events, Clock clock, PlatformTransactionManager txManager) {
        this.sessions = sessions;
        this.orders = orders;
        this.reservations = reservations;
        this.reservationService = reservationService;
        this.payments = payments;
        this.methodPolicy = methodPolicy;
        this.idempotency = idempotency;
        this.checkout = checkout;
        this.events = events;
        this.clock = clock;
        this.tx = new TransactionTemplate(txManager);
    }

    public CheckoutView repay(long userId, long sessionId, PaymentMethod method, String returnUrl, String idempotencyKey) {
        if (method == null) {
            throw InvalidRequestException.of("payment_method", "REQUIRED", null, "Chọn phương thức thanh toán.");
        }
        Optional<String> done = idempotency.begin(IDEM_SCOPE, userId, idempotencyKey);
        if (done.isPresent()) {
            return withPayment(userId, sessionId, method, returnUrl);
        }
        try {
            tx.executeWithoutResult(status -> switchMethod(userId, sessionId, method));
            CheckoutView v = withPayment(userId, sessionId, method, returnUrl);
            idempotency.complete(IDEM_SCOPE, userId, idempotencyKey, String.valueOf(sessionId));
            return v;
        } catch (RuntimeException e) {
            idempotency.abort(IDEM_SCOPE, userId, idempotencyKey);
            throw e;
        }
    }

    private void switchMethod(long userId, long sessionId, PaymentMethod method) {
        CheckoutSession s = sessions.lockById(sessionId).filter(x -> x.getUserId() == userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PAYMENT_SESSION_NOT_FOUND));
        if (s.getStatus() != SessionStatus.PAYMENT_PENDING && s.getStatus() != SessionStatus.INITIATED) {
            throw new BusinessException(ErrorCode.PAYMENT_SESSION_NOT_PENDING);
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (!now.isBefore(s.getExpiresAt())) {
            throw new BusinessException(ErrorCode.RESERVATION_EXPIRED);
        }
        // Trước khi đụng tới đơn / giao dịch đang chờ: dưới mức thì phiên giữ nguyên như cũ
        methodPolicy.require(method, s.getTotalAmount().setScale(0, RoundingMode.HALF_UP).longValueExact());
        List<Order> list = orders.findByCheckoutSessionIdOrderByIdAsc(sessionId);
        for (Order o : list) {
            o.setPaymentMethod(method);
            o.setPaymentStatus(PaymentStatus.PENDING);
            orders.save(o);
        }
        if (method == PaymentMethod.VNPAY) {
            // VNPay không cho mở lại một mã đã dùng ("Giao dịch đang được xử lý") → mỗi lần trả lại là một mã TR mới.
            // VietQR thì giữ mã cũ: khách có thể đã lưu ảnh QR.
            payments.cancelPending(sessionId, "RETRIED");
        }
        if (method == PaymentMethod.COD) {
            payments.cancelPending(sessionId, "SWITCHED_TO_COD");
            List<Long> ids = list.stream().map(Order::getId).toList();
            reservationService.confirmAll(reservations.findByOrderIdInOrderByProductVariantIdAsc(ids));
            s.complete(now);
            sessions.save(s);
            events.publishEvent(new CheckoutCreatedEvent(sessionId, userId, ids, PaymentMethod.COD.name(),
                    s.getTotalAmount().setScale(0, RoundingMode.HALF_UP).longValueExact()));
        }
    }

    private CheckoutView withPayment(long userId, long sessionId, PaymentMethod method, String returnUrl) {
        CheckoutView v = checkout.get(userId, sessionId);
        if (method == PaymentMethod.COD || !SessionStatus.PAYMENT_PENDING.name().equals(v.status())) {
            return v;
        }
        return v.withPayment(Objects.requireNonNull(payments.initiate(new PaymentInitiator.PaymentRequest(v.id(), v.code(),
                userId, v.summary().grandTotal(), method, v.reservationExpiresAt(), returnUrl))));
    }
}
