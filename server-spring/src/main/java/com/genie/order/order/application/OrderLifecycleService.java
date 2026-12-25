// Vòng đời đơn — người mua (UC-ORD-10, 11, 12; plan 2026-11-30 C5) + shop / hãng vận chuyển (UC-LOG-16, 01, 02, 03; plan C4)
package com.genie.order.order.application;

import com.genie.common.audit.AuditAction;
import com.genie.common.audit.AuditActor;
import com.genie.common.audit.AuditLogger;
import com.genie.common.domain.PaymentMethod;
import com.genie.common.domain.PaymentStatus;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.security.ClientInfo;
import com.genie.notification.admin.application.AdminInboxFacade;
import com.genie.notification.inbox.application.NotificationCommand;
import com.genie.notification.inbox.application.NotificationFacade;
import com.genie.notification.inbox.application.NotificationKind;
import com.genie.notification.inbox.application.NotificationLink;
import com.genie.order.checkout.application.CheckoutCompensation;
import com.genie.order.checkout.domain.CheckoutSession;
import com.genie.order.checkout.domain.CheckoutSessionRepository;
import com.genie.order.checkout.domain.SessionStatus;
import com.genie.order.order.domain.CancelledBy;
import com.genie.order.order.domain.Order;
import com.genie.order.order.domain.OrderRepository;
import com.genie.order.order.domain.OrderStatus;
import com.genie.order.order.event.HandoverOverdueEvent;
import com.genie.order.order.event.OrderCompletedEvent;
import com.genie.order.order.event.OrderStatusChangedEvent;
import com.genie.order.reservation.application.ReservationService;
import com.genie.order.reservation.domain.StockReservation;
import com.genie.order.reservation.domain.StockReservationRepository;
import com.genie.order.reservation.domain.StockReservationStatus;
import com.genie.shipping.shipment.event.ShipmentStatusChangedEvent;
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
    /** Lý do tự hủy vì shop không bàn giao (policy 10.7). */
    public static final String HANDOVER_TIMEOUT = "HANDOVER_TIMEOUT";

    private static final Set<OrderStatus> CANCELLED = Set.of(OrderStatus.CANCELLED, OrderStatus.CANCELLED_BY_VENDOR,
            OrderStatus.AUTO_CANCELLED);

    private static final java.time.format.DateTimeFormatter VN_TIME = java.time.format.DateTimeFormatter
            .ofPattern("HH:mm dd/MM/yyyy").withZone(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));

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
    private final Duration returnDecisionWindow;
    private final NotificationFacade notifications;
    private final AdminInboxFacade staffInbox;
    private final HandoverPolicy handover;

    public OrderLifecycleService(OrderRepository orders, CheckoutSessionRepository sessions,
                                 StockReservationRepository reservations, ReservationService reservationService,
                                 OrderEscrowGateway escrow, CancellationRefunds refunds, CheckoutCompensation compensation,
                                 OrderReadFacts facts, AuditLogger audit, ApplicationEventPublisher events, Clock clock,
                                 @Value("${genie.order.auto-complete-after:P7D}") Duration autoCompleteAfter,
                                 NotificationFacade notifications, AdminInboxFacade staffInbox,
                                 @Value("${genie.order.return-decision-window:PT48H}") Duration returnDecisionWindow,
                                 HandoverPolicy handover) {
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
        this.notifications = notifications;
        this.staffInbox = staffInbox;
        this.returnDecisionWindow = returnDecisionWindow;
        this.handover = handover;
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
        boolean paidOnline = cancelBeforeHandover(o, OrderStatus.CANCELLED, CancelledBy.CUSTOMER, reason, cleanNote, now);
        recordTransition(o, from, CancelledBy.CUSTOMER, userId, reason, now, client);
        return new BuyerOrderViews.CancelResult(o.getStatus().name(), paidOnline, List.of(o.getId()));
    }

    /**
     * Phần chung của khách hủy, shop từ chối và tự hủy vì trễ bàn giao: đổi trạng thái, trả hàng về kho, đóng ký quỹ hoặc
     * hoàn tiền, trả voucher / Điểm. Đơn đang chờ giao lại đã phát sinh hai lượt ship nên đi đường "hàng về shop" (policy
     * 10.5). Trả {@code true} khi đơn đã trả tiền online.
     */
    private boolean cancelBeforeHandover(Order o, OrderStatus to, CancelledBy by, String reason, String note,
                                         OffsetDateTime now) {
        boolean paidOnline = !isCod(o) && o.getPaymentConfirmedAt() != null;
        boolean shippedOnce = facts.wasReturnedToShop(o.getId());
        o.cancel(to, by, reason, note, now);
        orders.save(o);
        reservationService.returnAll(o.getId(), now);
        if (isCod(o)) {
            if (shippedOnce) {
                escrow.closeReturned(o.getId());
            } else {
                escrow.closeUnfunded(o.getId());
            }
        } else if (paidOnline) {
            refunds.refund(o.getId(), o.getOrderCode(), shippedOnce ? CancellationRefunds.Cause.DELIVERY_FAILED_RETURNED
                    : CancellationRefunds.Cause.ORDER_CANCELLED);
        }
        compensation.onOrderCancelled(o.getCheckoutSessionId(), o.getCustomerId(), o.getId());
        return paidOnline;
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

    /** Online {@code DELIVERED} hoặc COD {@code PAID} đã giao; hoặc đã hoàn một phần (C8 D24). */
    private static boolean completableAfterDelivery(Order o) {
        if (o.getDeliveredAt() == null) {
            return false;
        }
        return (o.getStatus() == OrderStatus.DELIVERED && !isCod(o)) || (o.getStatus() == OrderStatus.PAID && isCod(o))
                || o.getStatus() == OrderStatus.PARTIALLY_REFUNDED;   // plan C8 D24: hoàn một phần → hết hạn vẫn hoàn tất + giải ngân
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

    // ===== UC-LOG-16, UC-LOG-01 — shop xử lý đơn (plan C4 D1–D4) =====

    /** Lý do shop từ chối (D2). {@code OTHER} bắt buộc ghi chú. */
    public enum Reason { OUT_OF_STOCK, WRONG_PRICE, CANNOT_DELIVER_AREA, OTHER }

    /** Shop xác nhận (D1): online {@code PAID} / COD {@code PENDING_PAYMENT} → {@code CONFIRMED}; gọi lại → 200. */
    @Transactional
    public void confirm(long vendorId, long id, ClientInfo client) {
        confirm(owned(vendorId, id), false, client);
    }

    /**
     * Sàn tự xác nhận đơn quá 24 giờ (D3) — {@code AutoConfirmOrdersJob} gọi mỗi đơn một transaction. Đơn đã đổi trạng thái
     * (shop vừa xác nhận / hủy) hoặc chưa đủ hạn → bỏ qua.
     */
    @Transactional
    public void autoConfirm(long id, OffsetDateTime cutoff) {
        Order order = orders.lockById(id).orElse(null);
        if (order == null || order.getStatus() != awaitingStatus(order)) {
            return;
        }
        OffsetDateTime since = isCod(order) ? order.getCreatedAt() : order.getPaymentConfirmedAt();
        if (since != null && since.isAfter(cutoff)) {
            return;
        }
        confirm(order, true, ClientInfo.system());
    }

    private void confirm(Order order, boolean automatic, ClientInfo client) {
        OrderStatus previous = order.getStatus();
        if (previous == OrderStatus.CONFIRMED) {
            return;
        }
        if (previous != awaitingStatus(order)) {
            throw invalidStep();
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        order.confirmByVendor();
        order.setConfirmedAt(now);
        order.scheduleHandover(handover.dueAfterConfirm(now, facts.preOrderDays(order.getId())));
        order.setAutoConfirmed(automatic);
        if (automatic) {
            recordTransition(order, previous, CancelledBy.SYSTEM, null, "AUTO_CONFIRM_24H", now, client);
            notify(order.getVendorId(), order, "Genie đã tự xác nhận đơn", "Đơn chờ xác nhận quá 24 giờ");
        } else {
            recordTransition(order, previous, CancelledBy.VENDOR, order.getVendorId(), null, now, client);
        }
        notify(order.getCustomerId(), order, "Shop đã xác nhận đơn hàng", "Shop đang chuẩn bị hàng cho bạn");
    }

    /**
     * Shop từ chối (D2): từ {@code PAID} / COD {@code PENDING_PAYMENT} / {@code CONFIRMED} / {@code PREPARING} chưa bàn giao
     * → {@code CANCELLED_BY_VENDOR}; trả hàng về kho; COD → đóng ký quỹ chưa thu; online đã trả → {@link CancellationRefunds};
     * voucher / Điểm → {@link CheckoutCompensation#onOrderCancelled} — cùng đường hủy của khách (C5).
     */
    @Transactional
    public void reject(long vendorId, long id, Reason reason, String note, ClientInfo client) {
        Order order = owned(vendorId, id);
        if (reason == Reason.OTHER && (note == null || note.isBlank())) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "Cần ghi chú cho lý do khác.");
        }
        OrderStatus previous = order.getStatus();
        OffsetDateTime now = OffsetDateTime.now(clock);
        boolean allowed = previous == awaitingStatus(order) || previous == OrderStatus.CONFIRMED
                || previous == OrderStatus.PREPARING;
        if (!allowed || handingOver(order, now) || facts.hasOutboundShipment(order.getId())) {
            throw invalidStep();
        }
        String cleanNote = note == null || note.isBlank() ? null : note.strip();
        cancelBeforeHandover(order, OrderStatus.CANCELLED_BY_VENDOR, CancelledBy.VENDOR, reason.name(), cleanNote, now);
        recordTransition(order, previous, CancelledBy.VENDOR, vendorId, reason.name(), now, client);
        notify(order.getCustomerId(), order, "Shop đã từ chối đơn hàng",
                CancelReasonLabels.describe(reason.name(), cleanNote));
    }

    /** Shop đang gọi hãng tạo vận đơn đúng lúc này. */
    private static boolean handingOver(Order order, OffsetDateTime now) {
        return order.getShipmentClaimUntil() != null && order.getShipmentClaimUntil().isAfter(now);
    }

    // ===== Shop trễ bàn giao (policy 10.7; plan 2026-12-24 SL07) =====

    /**
     * Một đơn quá hạn bàn giao ({@code OverdueHandoverJob} gọi, mỗi đơn một transaction): nhắc ở hạn, cảnh báo 24 giờ trước
     * khi hủy, tự hủy sau 7 ngày trễ. Kiểm lại mọi điều kiện sau khi khóa; đơn đang bị khách / shop giữ thì để lượt sau.
     * Đơn quá 6 ngày mà chưa nhắc lần nào thì gửi thẳng cảnh báo cuối, và vẫn chờ đủ 24 giờ mới hủy.
     */
    @Transactional
    public OverdueHandoverJob.HandoverStep checkHandover(long id, OffsetDateTime now) {
        Order o = orders.lockIfFree(id).orElse(null);
        if (o == null || !HandoverPolicy.WAITING.contains(o.getStatus().name()) || handingOver(o, now)
                || facts.hasOutboundShipment(o.getId())) {
            return OverdueHandoverJob.HandoverStep.NONE;
        }
        OffsetDateTime due = handover.dueOf(o.getShippingExpectedAt(), o.getConfirmedAt());
        if (due == null || now.isBefore(due)) {
            return OverdueHandoverJob.HandoverStep.NONE;
        }
        if (handover.cancelDue(due, o.getHandoverFinalNoticeAt(), now)) {
            cancelOverdue(o, now);
            return OverdueHandoverJob.HandoverStep.CANCELLED;
        }
        boolean last = o.getHandoverFinalNoticeAt() == null && handover.finalNoticeDue(due, now);
        if (!last && o.getHandoverRemindedAt() != null) {
            return OverdueHandoverJob.HandoverStep.NONE;
        }
        if (o.getHandoverRemindedAt() == null) {
            o.setHandoverRemindedAt(now);
        }
        if (last) {
            o.setHandoverFinalNoticeAt(now);
        }
        orders.save(o);
        String cancelAt = VN_TIME.format(handover.autoCancelAt(due, o.getHandoverFinalNoticeAt(), now));
        if (last) {
            notify(o.getVendorId(), o, "Đơn sắp tự hủy vì chưa bàn giao", "Bàn giao trước " + cancelAt
                    + ", quá mốc này đơn tự hủy và tính vào tỷ lệ hủy của shop");
            notify(o.getCustomerId(), o, "Đơn hàng sắp tự hủy", "Shop chưa giao hàng. Đơn tự hủy vào " + cancelAt
                    + (isCod(o) ? "" : " và bạn được hoàn đủ tiền"));
        } else {
            notify(o.getVendorId(), o, "Đơn đã trễ hạn bàn giao", "Hãy giao cho đơn vị vận chuyển sớm. Đơn tự hủy vào "
                    + cancelAt);
            notify(o.getCustomerId(), o, "Shop giao hàng trễ", "Bạn có thể chờ thêm hoặc hủy đơn"
                    + (isCod(o) ? "" : " để nhận lại tiền") + ". Đơn tự hủy vào " + cancelAt + " nếu shop vẫn chưa giao");
        }
        events.publishEvent(new HandoverOverdueEvent(o.getId(), last, handover.autoCancelAt(due,
                o.getHandoverFinalNoticeAt(), now)));
        return last ? OverdueHandoverJob.HandoverStep.WARNED : OverdueHandoverJob.HandoverStep.REMINDED;
    }

    private void cancelOverdue(Order o, OffsetDateTime now) {
        OrderStatus from = o.getStatus();
        boolean paidOnline = cancelBeforeHandover(o, OrderStatus.CANCELLED_BY_VENDOR, CancelledBy.SYSTEM, HANDOVER_TIMEOUT,
                null, now);
        recordTransition(o, from, CancelledBy.SYSTEM, null, HANDOVER_TIMEOUT, now, ClientInfo.system());
        notify(o.getCustomerId(), o, "Đơn hàng đã tự hủy", "Shop không giao hàng đúng hạn. "
                + (paidOnline ? "Genie đang hoàn tiền về phương thức thanh toán của bạn" : "Bạn không bị thu tiền"));
        notify(o.getVendorId(), o, "Đơn đã tự hủy vì trễ bàn giao",
                "Hàng đã trở lại kho. Đơn này tính vào tỷ lệ hủy của shop");
    }

    /** Bắt đầu chuẩn bị (D4): {@code CONFIRMED} → {@code PREPARING}, hạn bàn giao muộn hơn giữa hạn cũ và 24 giờ nữa. */
    @Transactional
    public void prepare(long vendorId, long id, ClientInfo client) {
        Order order = owned(vendorId, id);
        if (order.getStatus() != OrderStatus.CONFIRMED) {
            throw invalidStep();
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        order.startPreparing();
        order.scheduleHandover(handover.dueAfterPrepare(
                handover.dueOf(order.getShippingExpectedAt(), order.getConfirmedAt()), now));
        recordTransition(order, OrderStatus.CONFIRMED, CancelledBy.VENDOR, vendorId, null, now, client);
    }

    /** Đã có vận đơn (D8): {@code PREPARING} → {@code READY_FOR_PICKUP}. Người gọi đã khóa đơn và kiểm trạng thái. */
    @Transactional
    public void handedOver(Order order, String trackingCode, ClientInfo client) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        order.readyForPickup();
        order.setReadyForPickupAt(now);
        order.setShipmentClaimUntil(null);
        order.setGhnOrderCode(trackingCode);   // cột lịch sử tên GHN — chứa mã vận đơn của mọi hãng (ENTITY 5.2)
        recordTransition(order, OrderStatus.PREPARING, CancelledBy.VENDOR, order.getVendorId(), null, now, client);
        notify(order.getCustomerId(), order, "Đơn hàng đã giao cho đơn vị vận chuyển", "Mã vận đơn " + trackingCode);
    }

    // ===== UC-LOG-03 — hãng vận chuyển (plan C4 D10, D12) =====

    /**
     * Đổi đơn theo trạng thái vận đơn chiều đi — {@code OrderShipmentListener} gọi đồng bộ trong transaction webhook. Sự kiện
     * có thể nhảy cóc (lỡ webhook lấy hàng) nên đi qua các bước trung gian hợp lệ.
     */
    @Transactional
    public void applyShipmentStatus(ShipmentStatusChangedEvent event) {
        Order order = orders.lockById(event.orderId()).orElseThrow();
        OffsetDateTime at = event.occurredAt();
        String next = event.status();
        if (next.equals("AWAITING_PICKUP")) {
            return;
        }
        if (next.equals("LOST")) {
            // policy 10.6: đơn giữ nguyên tới khi nhân viên xác minh — support mở khoản đòi hãng, báo khách / shop / nhân viên
            return;
        }
        if (order.getStatus() == OrderStatus.READY_FOR_PICKUP) {
            carrierStep(order, at, next, order::startDelivering);
            notify(order.getCustomerId(), order, "Đơn hàng đang được giao", "Hãng vận chuyển đã lấy hàng");
        }
        boolean retry = next.equals("OUT_FOR_DELIVERY") || next.equals("DELIVERED");
        if (retry && order.getStatus() == OrderStatus.DELIVERY_FAILED) {
            carrierStep(order, at, next, order::retryDelivery);
        }
        boolean returning = next.equals("RETURNING") || next.equals("RETURNED");
        if ((next.equals("FAILED") || returning) && order.getStatus() == OrderStatus.DELIVERING) {
            carrierStep(order, at, next, order::markDeliveryFailed);
            notify(order.getCustomerId(), order, "Giao hàng chưa thành công", "Vui lòng giữ liên lạc với bưu tá");
        }
        if (returning && order.getStatus() == OrderStatus.DELIVERY_FAILED) {
            carrierStep(order, at, next, order::startReturning);
        }
        if (next.equals("RETURNED") && order.getStatus() == OrderStatus.RETURNING) {
            // plan 2026-12-18: chưa hoàn tiền — chờ shop giao lại / xác nhận hoàn, khách hủy, hoặc hết hạn (job tự hoàn)
            OffsetDateTime due = at.plus(returnDecisionWindow);
            carrierStep(order, at, next, () -> order.markReturnedAwaitingAction(due));
            notify(order.getVendorId(), order, "Hàng đã hoàn về shop",
                    "Hãy giao lại hoặc xác nhận hoàn tiền trước " + VN_TIME.format(due));
            notify(order.getCustomerId(), order, "Đơn hàng chưa giao được",
                    "Hàng đã về lại shop. Shop sẽ liên hệ giao lại, hoặc bạn có thể hủy và nhận lại tiền");
        }
        if (next.equals("DELIVERED") && order.getStatus() == OrderStatus.DELIVERING) {
            carrierStep(order, at, next, () -> order.markDelivered(at));
            notify(order.getCustomerId(), order, "Giao hàng thành công", "Vui lòng xác nhận đã nhận hàng");
        }
    }

    /** Kết quả đóng đơn thất lạc: đơn COD (sàn nạp ký quỹ bằng khoản đòi) hay đã trả online (đã mở hoàn tiền). */
    public record LostClosure(long orderId, String orderCode, boolean cod, boolean paidOnline) {
    }

    /**
     * Nhân viên xác nhận hãng làm mất kiện chiều đi (policy 10.6; plan sửa sổ cái L03.05): đơn → {@code CANCELLED}
     * ({@code SYSTEM}, {@code CARRIER_LOST} — không tính vào tỷ lệ hủy của shop). <b>Không</b> trả tồn kho (hàng đã mất). Đã trả
     * online → {@link CancellationRefunds} nguyên nhân {@code CARRIER_LOST} (sàn ứng tiền, không rút ký quỹ); voucher / Điểm
     * trả theo policy 10.4 qua {@link CheckoutCompensation#onOrderCancelled} — nơi duy nhất trả Điểm. Người gọi đã khóa đơn.
     */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public LostClosure closeLost(long orderId, OffsetDateTime now) {
        Order o = orders.lockById(orderId).orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
        if (!Order.lostCancellable(o.getStatus())) {
            throw invalidStep();
        }
        OrderStatus from = o.getStatus();
        boolean cod = isCod(o);
        boolean paidOnline = !cod && o.getPaymentConfirmedAt() != null;
        o.cancelLost(now);
        orders.save(o);
        if (paidOnline) {
            refunds.refund(o.getId(), o.getOrderCode(), CancellationRefunds.Cause.CARRIER_LOST);
        }
        compensation.onOrderCancelled(o.getCheckoutSessionId(), o.getCustomerId(), o.getId());
        recordTransition(o, from, CancelledBy.SYSTEM, null, "CARRIER_LOST", now, ClientInfo.system());
        return new LostClosure(o.getId(), o.getOrderCode(), cod, paidOnline);
    }

    /**
     * Tiền COD đã về sàn (C4 D16): {@code DELIVERED → PAID}; đơn đang trả hàng chỉ ghi nhận tiền (plan C8 D23). {@code OrderPaymentFacade.markCodRemitted} gọi rồi phát
     * {@code OrderPaidEvent} ({@code CodRemittedCompletionListener} hoàn tất nếu đã tới hạn — C5 Q14).
     *
     * @throws BusinessException {@code 409 GNE-ORD-4092} khi không phải đơn COD đã giao
     */
    @Transactional
    public Order codRemitted(long id, OffsetDateTime at) {
        Order order = orders.lockById(id).orElseThrow(() -> new BusinessException(ErrorCode.SELLER_ORDER_NOT_FOUND));
        if (!isCod(order) || !COD_REMITTABLE.contains(order.getStatus())
                || (order.getStatus() != OrderStatus.DELIVERED && order.getDeliveredAt() == null)) {
            throw invalidStep();
        }
        if (order.getStatus() == OrderStatus.DELIVERED) {
            order.markPaid(at);
            recordTransition(order, OrderStatus.DELIVERED, CancelledBy.SYSTEM, null, COD_REMITTED, at, ClientInfo.system());
        } else {
            order.recordCodCollected(at);   // plan C8 D23: đơn đang / vừa trả hàng — ghi nhận tiền, giữ trạng thái
            orders.save(order);
        }
        return order;
    }

    /**
     * Đơn COD đã giao, chưa đối soát, được nhận tiền thu hộ (C4 D16 + plan C8 D23): {@code DELIVERED}, hoặc đang có yêu cầu trả
     * hàng ({@code RETURN_REQUESTED / RETURN_APPROVED}) / vừa đóng yêu cầu không hoàn ({@code RETURN_REJECTED → COMPLETED}).
     */
    // ===== Hàng hoàn về shop — chờ xử lý (plan 2026-12-18) =====

    /** Shop giao lại: {@code RETURNED_AWAITING_ACTION} → {@code PREPARING}; tạo vận đơn mới như bình thường (phí shop chịu). */
    @Transactional
    public void redeliver(long vendorId, long id, ClientInfo client) {
        Order order = owned(vendorId, id);
        if (order.getStatus() != OrderStatus.RETURNED_AWAITING_ACTION) {
            throw invalidStep();
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        order.redeliver();
        order.setShipmentClaimUntil(null);
        order.scheduleHandover(handover.dueAfterPrepare(null, now));
        recordTransition(order, OrderStatus.RETURNED_AWAITING_ACTION, CancelledBy.VENDOR, vendorId, "REDELIVER", now,
                client);
        notify(order.getCustomerId(), order, "Shop sẽ giao lại đơn hàng", "Shop đang gửi lại hàng cho đơn vị vận chuyển");
    }

    /** Shop xác nhận kết thúc đơn hàng hoàn về và hoàn tiền cho khách. */
    @Transactional
    public void confirmReturnRefund(long vendorId, long id, ClientInfo client) {
        Order order = owned(vendorId, id);
        requireAwaitingReturn(order);
        finishReturn(order, CancelledBy.VENDOR, vendorId, "VENDOR_CONFIRMED", OffsetDateTime.now(clock), client);
    }

    /** Khách không chờ giao lại: hủy và nhận lại tiền (API 7.5). */
    @Transactional
    public void refundReturnedByCustomer(long userId, long id, ClientInfo client) {
        Order order = orders.lockById(id).filter(x -> x.getCustomerId() == userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
        requireAwaitingReturn(order);
        finishReturn(order, CancelledBy.CUSTOMER, userId, "CUSTOMER_REQUESTED", OffsetDateTime.now(clock), client);
    }

    /** Job: quá hạn mà shop / khách chưa xử lý → tự hoàn tiền; đơn đang bị giữ / đã đổi → {@code false}. */
    @Transactional
    public boolean expireReturnDecision(long id, OffsetDateTime now) {
        Order order = orders.lockIfFree(id).orElse(null);
        if (order == null || order.getStatus() != OrderStatus.RETURNED_AWAITING_ACTION
                || order.getReturnDecisionDueAt() == null || order.getReturnDecisionDueAt().isAfter(now)) {
            return false;
        }
        finishReturn(order, CancelledBy.SYSTEM, null, "RETURN_DECISION_TIMEOUT", now, ClientInfo.system());
        return true;
    }

    public Duration returnDecisionWindow() {
        return returnDecisionWindow;
    }

    private static void requireAwaitingReturn(Order order) {
        if (order.getStatus() != OrderStatus.RETURNED_AWAITING_ACTION) {
            throw invalidStep();
        }
    }

    /**
     * Kết thúc đơn hàng hoàn về (D12 cũ): {@code RETURNED_TO_VENDOR}, trả hàng về kho; online → hoàn tiền
     * ({@link CancellationRefunds}); COD → payment đóng ký quỹ chưa thu (EscrowOrderStatusListener).
     */
    private void finishReturn(Order order, CancelledBy actor, Long actorId, String reason, OffsetDateTime now,
                              ClientInfo client) {
        order.markReturnedToVendor();
        reservationService.returnAll(order.getId(), now);
        if (!isCod(order)) {
            refunds.refund(order.getId(), order.getOrderCode(), CancellationRefunds.Cause.DELIVERY_FAILED_RETURNED);
        }
        recordTransition(order, OrderStatus.RETURNED_AWAITING_ACTION, actor, actorId, reason, now, client);
        String detail = isCod(order) ? "Đơn đã kết thúc, bạn không bị thu tiền"
                : "Genie đang hoàn tiền về phương thức thanh toán của bạn";
        if (actor != CancelledBy.CUSTOMER) {
            notify(order.getCustomerId(), order, "Đơn hàng đã kết thúc", detail);
        }
        if (actor != CancelledBy.VENDOR) {
            notify(order.getVendorId(), order, "Đơn hàng hoàn về đã kết thúc",
                    actor == CancelledBy.CUSTOMER ? "Khách đã chọn hủy và nhận lại tiền" : "Quá hạn xử lý, Genie đã hoàn tiền cho khách");
        }
    }

    public static final Set<OrderStatus> COD_REMITTABLE = Set.of(OrderStatus.DELIVERED, OrderStatus.RETURN_REQUESTED,
            OrderStatus.RETURN_APPROVED, OrderStatus.RETURN_REJECTED, OrderStatus.COMPLETED);

    private void carrierStep(Order order, OffsetDateTime at, String carrierStatus, Runnable transition) {
        OrderStatus previous = order.getStatus();
        transition.run();
        recordTransition(order, previous, CancelledBy.SYSTEM, null, "CARRIER_" + carrierStatus, at, ClientInfo.system());
    }

    private Order owned(long vendorId, long id) {
        return orders.lockForVendor(id, vendorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SELLER_ORDER_NOT_FOUND));
    }

    /** Trạng thái "đơn mới chờ shop" (D1). */
    private static OrderStatus awaitingStatus(Order order) {
        return isCod(order) ? OrderStatus.PENDING_PAYMENT : OrderStatus.PAID;
    }

    static BusinessException invalidStep() {
        return new BusinessException(ErrorCode.ORDER_CANNOT_CANCEL, "Trạng thái đơn hàng không phù hợp với thao tác này.");
    }

    private void notify(long userId, Order order, String title, String detail) {
        notifications.send(NotificationCommand.of(userId, NotificationKind.ORDER_STATUS_CHANGED, title,
                order.getOrderCode() + " — " + detail, NotificationLink.of("ORDER", order.getId())));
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
