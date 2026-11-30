// Vòng đời đơn phía người mua — hủy, hủy nhóm, đã nhận hàng, tự hoàn tất (UC-ORD-10, 11, 12; plan 2026-11-30 C5 Q1, mục 3.4)
package com.genie.order.order.application;

import com.genie.common.audit.AuditAction;
import com.genie.common.audit.AuditActor;
import com.genie.common.audit.AuditLogger;
import com.genie.common.domain.PaymentMethod;
import com.genie.common.domain.PaymentStatus;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.security.ClientInfo;
import com.genie.order.checkout.application.CheckoutCompensation;
import com.genie.order.checkout.domain.CheckoutSession;
import com.genie.order.checkout.domain.CheckoutSessionRepository;
import com.genie.order.checkout.domain.SessionStatus;
import com.genie.order.order.domain.CancelledBy;
import com.genie.order.order.domain.Order;
import com.genie.order.order.domain.OrderRepository;
import com.genie.order.order.domain.OrderStatus;
import com.genie.order.order.event.OrderCompletedEvent;
import com.genie.order.order.event.OrderStatusChangedEvent;
import com.genie.order.reservation.application.ReservationService;
import com.genie.order.reservation.domain.StockReservation;
import com.genie.order.reservation.domain.StockReservationRepository;
import com.genie.order.reservation.domain.StockReservationStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mọi đổi trạng thái đơn của C5 đi qua đây (README 2026-11-28 mục 4 — C4 dùng lại {@link #recordTransition} và thêm phương
 * thức của shop). Khóa dòng đơn {@code FOR UPDATE} TRƯỚC ký quỹ (Q16); riêng đơn online chưa trả tiền khóa phiên trước rồi tới
 * đơn — cùng thứ tự với IPN ({@code OrderPaymentFacade.markSessionPaid}) và cron hủy phiên.
 */
@Service
public class OrderLifecycleService {

    /** Lý do ghi nhật ký / sự kiện. */
    public static final String BUYER_CONFIRMED = "BUYER_CONFIRMED";
    public static final String AUTO_COMPLETE = "AUTO_COMPLETE_7D";
    public static final String COD_REMITTED = "COD_REMITTED";
    /** {@code details.hint} của {@code GNE-ORD-4092} / {@code 4095}. */
    public static final String HINT_RETURN_AFTER_DELIVERY = "RETURN_AFTER_DELIVERY";
    public static final String HINT_CANCEL_SESSION = "CANCEL_SESSION";
    public static final String HINT_ALREADY_CANCELLED = "ALREADY_CANCELLED";
    public static final String HINT_RETURN_IN_PROGRESS = "RETURN_IN_PROGRESS";
    public static final String COD_AWAITING_REMITTANCE = "COD_AWAITING_REMITTANCE";
    public static final String ESCROW_ON_HOLD = "ESCROW_ON_HOLD";

    private static final Set<OrderStatus> CANCELLED = Set.of(OrderStatus.CANCELLED, OrderStatus.CANCELLED_BY_VENDOR,
            OrderStatus.AUTO_CANCELLED);

    private final OrderRepository orders;
    private final CheckoutSessionRepository sessions;
    private final StockReservationRepository reservations;
    private final ReservationService reservationService;
    private final OrderEscrowGateway escrow;
    private final CancellationRefunds refunds;
    private final CheckoutCompensation compensation;
    private final OrderReadFacts facts;
    private final AuditLogger audit;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final Duration autoCompleteAfter;

    public OrderLifecycleService(OrderRepository orders, CheckoutSessionRepository sessions,
                                 StockReservationRepository reservations, ReservationService reservationService,
                                 OrderEscrowGateway escrow, CancellationRefunds refunds, CheckoutCompensation compensation,
                                 OrderReadFacts facts, AuditLogger audit, ApplicationEventPublisher events, Clock clock,
                                 @Value("${genie.order.auto-complete-after:P7D}") Duration autoCompleteAfter) {
        this.orders = orders;
        this.sessions = sessions;
        this.reservations = reservations;
        this.reservationService = reservationService;
        this.escrow = escrow;
        this.refunds = refunds;
        this.compensation = compensation;
        this.facts = facts;
        this.audit = audit;
        this.events = events;
        this.clock = clock;
        this.autoCompleteAfter = autoCompleteAfter;
    }

    public Duration autoCompleteAfter() {
        return autoCompleteAfter;
    }

    // ===== UC-ORD-10 — khách hủy một đơn (API 7.3) =====

    @Transactional
    public BuyerOrderViews.CancelResult cancelByCustomer(long userId, long orderId, String reasonCode, String note,
                                                         ClientInfo client) {
        String cleanNote = CustomerCancelReason.validate(reasonCode, note);
        String reason = reasonCode.trim();
        // Đọc trước (không khóa) để chọn đường: đơn online chưa trả → khóa PHIÊN trước rồi mới tới đơn (Q8)
        OrderReadFacts.Peek peek = facts.peek(orderId).filter(p -> p.customerId() == userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
        if ("PENDING_PAYMENT".equals(peek.status()) && !"COD".equals(peek.paymentMethod())
                && peek.checkoutSessionId() != null) {
            if (facts.ordersInSession(peek.checkoutSessionId()) > 1) {
                throw conflict(ErrorCode.ORDER_CANNOT_CANCEL, HINT_CANCEL_SESSION);
            }
            List<Long> ids = cancelSessionLocked(userId, peek.checkoutSessionId(), reason, cleanNote, client);
            return new BuyerOrderViews.CancelResult(OrderStatus.CANCELLED.name(), false, ids);
        }
        Order o = orders.lockById(orderId).filter(x -> x.getCustomerId() == userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
        if (CANCELLED.contains(o.getStatus())) {
            throw conflict(ErrorCode.ORDER_CANNOT_CANCEL, HINT_ALREADY_CANCELLED);
        }
        if (!cancellableByCustomer(o) || facts.hasOutboundShipment(o.getId())) {
            throw conflict(ErrorCode.ORDER_CANNOT_CANCEL, HINT_RETURN_AFTER_DELIVERY);
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        OrderStatus from = o.getStatus();
        boolean cod = isCod(o);
        boolean paidOnline = !cod && o.getPaymentConfirmedAt() != null;
        o.cancel(OrderStatus.CANCELLED, CancelledBy.CUSTOMER, reason, cleanNote, now);
        orders.save(o);
        reservationService.returnAll(o.getId(), now);
        if (cod) {
            escrow.closeUnfunded(o.getId());
        } else if (paidOnline) {
            refunds.refund(o.getId(), o.getOrderCode(), "ORDER_CANCELLED");
        }
        compensation.onOrderCancelled(o.getCheckoutSessionId(), userId, o.getId());
        recordTransition(o, from, CancelledBy.CUSTOMER, userId, reason, now, client);
        return new BuyerOrderViews.CancelResult(o.getStatus().name(), paidOnline, List.of(o.getId()));
    }

    /** Khách hủy được: COD chờ shop / online đã trả, cùng {@code CONFIRMED}, {@code PREPARING} — đều trước khi giao. */
    static boolean cancellableByCustomer(Order o) {
        return switch (o.getStatus()) {
            case PENDING_PAYMENT -> isCod(o);
            case PAID -> o.getDeliveredAt() == null;
            case CONFIRMED, PREPARING -> true;
            default -> false;
        };
    }

    // ===== UC-ORD-10 — khách hủy cả nhóm đơn chưa thanh toán (API 6.13) =====

    @Transactional
    public BuyerOrderViews.CancelSessionResult cancelSession(long userId, long sessionId, String reasonCode, String note,
                                                             ClientInfo client) {
        String cleanNote = CustomerCancelReason.validate(reasonCode, note);
        return new BuyerOrderViews.CancelSessionResult(cancelSessionLocked(userId, sessionId, reasonCode.trim(), cleanNote,
                client));
    }

    private List<Long> cancelSessionLocked(long userId, long sessionId, String reason, String note, ClientInfo client) {
        CheckoutSession s = sessions.lockById(sessionId).filter(x -> x.getUserId() == userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PAYMENT_SESSION_NOT_FOUND));
        if (s.getStatus() != SessionStatus.INITIATED && s.getStatus() != SessionStatus.PAYMENT_PENDING) {
            throw new BusinessException(ErrorCode.PAYMENT_SESSION_NOT_PENDING);
        }
        List<Order> list = orders.findByCheckoutSessionIdOrderByIdAsc(sessionId);
        List<Long> ids = list.stream().map(Order::getId).toList();
        List<StockReservation> held = ids.isEmpty() ? List.of()
                : reservations.findByOrderIdInOrderByProductVariantIdAsc(ids);
        if (held.stream().anyMatch(r -> r.getStatus() == StockReservationStatus.CONFIRMED)) {
            throw new BusinessException(ErrorCode.PAYMENT_SESSION_NOT_PENDING);   // IPN vừa chốt thanh toán
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        for (StockReservation r : held) {
            reservationService.releaseIfActive(r, StockReservationStatus.RELEASED, now);
        }
        s.cancel();
        sessions.save(s);
        // Giao dịch cổng đang chờ để nguyên: tiền tới muộn đi nhánh LATE của C3 (ghi nợ hoàn khách + báo Staff) — Q8
        List<Long> cancelled = new ArrayList<>();
        for (Order o : list) {
            if (o.getStatus() != OrderStatus.PENDING_PAYMENT) {
                continue;
            }
            o.cancel(OrderStatus.CANCELLED, CancelledBy.CUSTOMER, reason, note, now);
            o.setPaymentStatus(PaymentStatus.CANCELLED);
            orders.save(o);
            recordTransition(o, OrderStatus.PENDING_PAYMENT, CancelledBy.CUSTOMER, userId, reason, now, client);
            cancelled.add(o.getId());
        }
        compensation.onSessionCancelled(sessionId, userId, cancelled);
        return cancelled;
    }

    // ===== UC-ORD-11 — khách xác nhận đã nhận hàng (API 7.4) =====

    @Transactional
    public BuyerOrderViews.ConfirmResult confirmReceipt(long userId, long orderId, ClientInfo client) {
        Order o = orders.lockById(orderId).filter(x -> x.getCustomerId() == userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
        if (o.getStatus() == OrderStatus.COMPLETED) {   // bấm lại → kết quả cũ, không giải ngân lần hai
            boolean released = escrow.of(o.getId()).map(e -> "RELEASED".equals(e.status())).orElse(false);
            return new BuyerOrderViews.ConfirmResult(OrderStatus.COMPLETED.name(), o.getCompletedAt(), released, null);
        }
        if (!delivered(o)) {
            throw new BusinessException(ErrorCode.ORDER_NOT_DELIVERED);
        }
        if (facts.hasOpenRefund(o.getId())) {
            throw conflict(ErrorCode.ORDER_NOT_DELIVERED, HINT_RETURN_IN_PROGRESS);
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        o.markCustomerConfirmed(now);
        boolean completable = !(o.getStatus() == OrderStatus.DELIVERED && isCod(o));   // COD phải đối soát (PAID) trước
        boolean held = escrow.of(o.getId()).map(OrderEscrowGateway.EscrowView::held).orElse(false);
        if (completable && held) {
            completeAndRelease(o, CancelledBy.CUSTOMER, userId, BUYER_CONFIRMED, now, client);
            return new BuyerOrderViews.ConfirmResult(OrderStatus.COMPLETED.name(), now, true, null);
        }
        orders.save(o);
        return new BuyerOrderViews.ConfirmResult(o.getStatus().name(), null, false,
                isCod(o) && o.getStatus() == OrderStatus.DELIVERED ? COD_AWAITING_REMITTANCE : ESCROW_ON_HOLD);
    }

    // ===== UC-ORD-12 — tự hoàn tất =====

    /**
     * Một đơn tới hạn (cron gọi trong transaction riêng của đơn). Khóa {@code SKIP LOCKED} — đơn đang bị khách / luồng khác
     * giữ thì để lượt sau. Kiểm lại mọi điều kiện sau khi khóa. {@code true} = đã hoàn tất và giải ngân.
     */
    @Transactional
    public boolean autoComplete(long orderId, OffsetDateTime now) {
        Order o = orders.lockIfFree(orderId).orElse(null);
        if (o == null || !completableAfterDelivery(o) || o.getDeliveredAt().isAfter(now.minus(autoCompleteAfter))
                || facts.hasOpenRefund(o.getId())
                || !escrow.of(o.getId()).map(OrderEscrowGateway.EscrowView::held).orElse(false)) {
            return false;
        }
        completeAndRelease(o, CancelledBy.SYSTEM, null, AUTO_COMPLETE, now, ClientInfo.system());
        return true;
    }

    /**
     * Đơn COD vừa đối soát xong ({@code DELIVERED → PAID}, ký quỹ {@code HELD} — C4 nạp ký quỹ TRƯỚC khi phát
     * {@code OrderPaidEvent}): khách đã xác nhận hoặc đã quá hạn trả hàng → hoàn tất + giải ngân ngay (UC-LOG-03 b4; Q14).
     * Chạy trong transaction đối soát.
     */
    @Transactional
    public boolean completeAfterRemittance(long orderId, OffsetDateTime now) {
        Order o = orders.findById(orderId).orElse(null);
        if (o == null || !isCod(o) || !completableAfterDelivery(o)) {
            return false;
        }
        boolean due = o.getCustomerConfirmedAt() != null || !o.getDeliveredAt().isAfter(now.minus(autoCompleteAfter));
        if (!due || facts.hasOpenRefund(o.getId())
                || !escrow.of(o.getId()).map(OrderEscrowGateway.EscrowView::held).orElse(false)) {
            return false;
        }
        completeAndRelease(o, CancelledBy.SYSTEM, null, COD_REMITTED, now, ClientInfo.system());
        return true;
    }

    /** Online {@code DELIVERED} hoặc COD {@code PAID} đã giao. */
    private static boolean completableAfterDelivery(Order o) {
        if (o.getDeliveredAt() == null) {
            return false;
        }
        return (o.getStatus() == OrderStatus.DELIVERED && !isCod(o)) || (o.getStatus() == OrderStatus.PAID && isCod(o));
    }

    private void completeAndRelease(Order o, CancelledBy actor, Long actorUserId, String trigger, OffsetDateTime now,
                                    ClientInfo client) {
        OrderStatus from = o.getStatus();
        o.complete(now);
        orders.save(o);
        if (!escrow.releaseNow(o.getId(), now)) {
            // Ký quỹ đã kiểm HELD ngay trước — không giải ngân được nghĩa là dữ liệu lệch: rollback, không hoàn tất "mồ côi"
            throw new IllegalStateException("Không giải ngân được ký quỹ của đơn " + o.getOrderCode());
        }
        recordTransition(o, from, actor, actorUserId, trigger, now, client);
        events.publishEvent(new OrderCompletedEvent(o.getId(), o.getOrderCode(), o.getCustomerId(), o.getVendorId(), now,
                trigger, true));
    }

    // ===== dùng chung =====

    /**
     * Nhật ký {@code ORDER_STATUS_CHANGED} + {@link OrderStatusChangedEvent} sau khi entity đã đổi trạng thái. C4 dùng lại cho
     * các bước của shop / hãng.
     */
    public void recordTransition(Order o, OrderStatus from, CancelledBy actor, Long actorUserId, String reason,
                                 OffsetDateTime now, ClientInfo client) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("order_code", o.getOrderCode());
        details.put("from", from.name());
        details.put("to", o.getStatus().name());
        details.put("actor", actor.name());
        details.put("reason", reason);
        if (actorUserId != null) {
            audit.record(AuditAction.ORDER_STATUS_CHANGED, actorUserId, String.valueOf(o.getId()), details,
                    client == null ? ClientInfo.system() : client, true);
        } else {
            audit.record(AuditAction.ORDER_STATUS_CHANGED, AuditActor.SYSTEM, String.valueOf(o.getId()), details,
                    client == null ? ClientInfo.system() : client, true);
        }
        events.publishEvent(new OrderStatusChangedEvent(o.getId(), o.getOrderCode(), o.getCustomerId(), o.getVendorId(),
                from.name(), o.getStatus().name(), actor.name(), reason, now));
    }

    static boolean isCod(Order o) {
        return o.getPaymentMethod() == PaymentMethod.COD;
    }

    /** Đơn đã tới tay khách: {@code DELIVERED}, hoặc {@code PAID} của đơn COD đã giao (đã đối soát). */
    static boolean delivered(Order o) {
        return o.getStatus() == OrderStatus.DELIVERED
                || (o.getStatus() == OrderStatus.PAID && isCod(o) && o.getDeliveredAt() != null);
    }

    private static BusinessException conflict(ErrorCode code, String hint) {
        return new BusinessException(code, Map.of("hint", hint));
    }
}
