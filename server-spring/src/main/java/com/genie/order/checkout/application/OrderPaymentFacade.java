// Cửa của module order cho module payment (UC-PAY-01, 03, 05; plan C3 D4, N2) — payment → order, order KHÔNG import payment
package com.genie.order.checkout.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.common.audit.AuditAction;
import com.genie.common.audit.AuditActor;
import com.genie.common.audit.AuditLogger;
import com.genie.common.security.ClientInfo;
import com.genie.order.checkout.domain.CheckoutSession;
import com.genie.order.checkout.domain.CheckoutSessionRepository;
import com.genie.order.checkout.domain.SessionStatus;
import com.genie.order.order.application.OrderLifecycleService;
import com.genie.order.order.domain.Order;
import com.genie.order.order.domain.OrderItemRepository;
import com.genie.order.order.domain.OrderRepository;
import com.genie.order.order.domain.OrderStatus;
import com.genie.order.order.event.OrderPaidEvent;
import com.genie.order.reservation.application.ReservationService;
import com.genie.order.reservation.domain.StockReservation;
import com.genie.order.reservation.domain.StockReservationRepository;
import com.genie.order.reservation.domain.StockReservationStatus;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@code ModuleBoundaryTest} chỉ cho module khác chạm {@code order..application} — facade này trả DTO thuần
 * ({@link OrderMoney}, {@link SessionInfo}, {@link SessionPaid}), không lộ entity {@code Order}.
 */
@Component
public class OrderPaymentFacade {

    /** Phiên checkout nhìn từ phía thanh toán. {@code status} ∈ {@code INITIATED, PAYMENT_PENDING, COMPLETED, FAILED, EXPIRED}. */
    public record SessionInfo(long id, String code, long userId, String status, String paymentMethod, long totalAmount,
                              OffsetDateTime expiresAt) {
        public boolean awaitingPayment() {
            return "INITIATED".equals(status) || "PAYMENT_PENDING".equals(status);
        }
    }

    /** Kết quả ghi nhận đã trả tiền cho cả phiên. */
    public enum PaidResult {
        /** Đã chốt: mọi đơn con {@code PAID}, tồn kho trừ cứng, phiên {@code COMPLETED}. */
        PAID,
        /** Phiên đã {@code COMPLETED} trước đó (vd giao dịch khác của cùng phiên đã thành công) — không đổi gì. */
        ALREADY_COMPLETED,
        /** Phiên đã hết hạn / đơn đã tự hủy, giữ chỗ đã nhả — không hồi sinh được (plan C3 D10): sàn phải hoàn tiền. */
        LATE
    }

    public record SessionPaid(PaidResult result, long userId, List<OrderMoney> orders) {
    }

    private final OrderRepository orders;
    private final OrderItemRepository items;
    private final CheckoutSessionRepository sessions;
    private final StockReservationRepository reservations;
    private final ReservationService reservationService;
    private final FlashSaleReservations flashSales;
    private final AuditLogger audit;
    private final ApplicationEventPublisher events;
    private final ObjectMapper json;
    private final OrderLifecycleService lifecycle;

    public OrderPaymentFacade(OrderRepository orders, OrderItemRepository items, CheckoutSessionRepository sessions,
                              StockReservationRepository reservations, ReservationService reservationService,
                              FlashSaleReservations flashSales, AuditLogger audit, ApplicationEventPublisher events,
                              ObjectMapper json, OrderLifecycleService lifecycle) {
        this.orders = orders;
        this.items = items;
        this.sessions = sessions;
        this.reservations = reservations;
        this.reservationService = reservationService;
        this.flashSales = flashSales;
        this.audit = audit;
        this.events = events;
        this.json = json;
        this.lifecycle = lifecycle;
    }

    /** Thông tin phiên để thanh toán (rỗng khi không có). */
    @Transactional(readOnly = true)
    public Optional<SessionInfo> session(long sessionId) {
        return sessions.findById(sessionId).map(s -> {
            List<Order> list = orders.findByCheckoutSessionIdOrderByIdAsc(sessionId);
            String method = list.isEmpty() || list.get(0).getPaymentMethod() == null ? null
                    : list.get(0).getPaymentMethod().name();
            return new SessionInfo(s.getId(), OrderCodeGenerator.sessionCode(s.getId()), s.getUserId(), s.getStatus().name(),
                    method, money(s.getTotalAmount()), s.getExpiresAt());
        });
    }

    /**
     * Cổng thanh toán báo đã nhận đủ tiền cho phiên (UC-PAY-03 b7). Khóa phiên {@code FOR UPDATE} (cron hủy phiên dùng
     * {@code SKIP LOCKED} nên không chạy đè): còn chờ → chốt giữ chỗ (trừ tồn cứng), mọi đơn con {@code PAID}, phiên
     * {@code COMPLETED}, nhật ký {@code ORDER_STATUS_CHANGED}, phát {@link OrderPaidEvent}. Chạy trong transaction của IPN.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public SessionPaid markSessionPaid(long sessionId, OffsetDateTime now) {
        CheckoutSession s = sessions.lockById(sessionId)
                .orElseThrow(() -> new IllegalStateException("Không có phiên checkout " + sessionId));
        List<Order> list = orders.findByCheckoutSessionIdOrderByIdAsc(sessionId);
        List<Long> ids = list.stream().map(Order::getId).toList();
        if (s.getStatus() == SessionStatus.COMPLETED) {
            return new SessionPaid(PaidResult.ALREADY_COMPLETED, s.getUserId(), moneyOf(ids));
        }
        List<StockReservation> held = ids.isEmpty() ? List.of()
                : reservations.findByOrderIdInOrderByProductVariantIdAsc(ids);
        boolean awaiting = s.getStatus() == SessionStatus.INITIATED || s.getStatus() == SessionStatus.PAYMENT_PENDING;
        if (!awaiting || list.stream().anyMatch(o -> o.getStatus() != OrderStatus.PENDING_PAYMENT)
                || held.stream().anyMatch(r -> r.getStatus() != StockReservationStatus.ACTIVE)) {
            return new SessionPaid(PaidResult.LATE, s.getUserId(), moneyOf(ids));
        }
        reservationService.confirmAll(held);
        flashSales.confirm(sessionId);   // suất Flash Sale đang giữ → đã bán (plan C6 D17)
        for (Order o : list) {
            o.markPaid(now);
            orders.save(o);
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("order_code", o.getOrderCode());
            details.put("from", OrderStatus.PENDING_PAYMENT.name());
            details.put("to", OrderStatus.PAID.name());
            details.put("reason", "PAYMENT_CONFIRMED");
            details.put("payment_method", o.getPaymentMethod() == null ? null : o.getPaymentMethod().name());
            audit.record(AuditAction.ORDER_STATUS_CHANGED, AuditActor.SYSTEM, String.valueOf(o.getId()), details,
                    ClientInfo.system(), true);
            events.publishEvent(new OrderPaidEvent(o.getId(), o.getOrderCode(), sessionId, o.getCustomerId(),
                    o.getVendorId(), o.getPaymentMethod() == null ? null : o.getPaymentMethod().name(), now));
        }
        s.complete(now);
        sessions.save(s);
        return new SessionPaid(PaidResult.PAID, s.getUserId(), moneyOf(ids));
    }

    /**
     * Cổng báo một lần thanh toán thất bại / khách hủy (UC-PAY-03 b7; plan C3 D7): đơn giữ {@code PENDING_PAYMENT}
     * ({@code payment_status = FAILED}), phiên vẫn chờ — khách thanh toán lại được tới hết giữ chỗ; cron UC-ORD-08 nhả khi hết hạn.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void markSessionPaymentFailed(long sessionId) {
        sessions.lockById(sessionId).ifPresent(s -> {
            for (Order o : orders.findByCheckoutSessionIdOrderByIdAsc(sessionId)) {
                if (o.getStatus() == OrderStatus.PENDING_PAYMENT) {
                    o.markPaymentFailed();
                    orders.save(o);
                }
            }
        });
    }

    /** Số tiền của các đơn con (giữ thứ tự id tăng dần). */
    @Transactional(readOnly = true)
    public List<OrderMoney> moneyOf(Collection<Long> orderIds) {
        if (orderIds.isEmpty()) {
            return List.of();
        }
        List<Order> list = orders.findAllById(orderIds).stream()
                .sorted((a, b) -> Long.compare(a.getId(), b.getId())).toList();
        Map<Long, long[]> sums = new HashMap<>();
        for (Object[] row : items.sumGrossAndCommission(orderIds)) {
            sums.put(((Number) row[0]).longValue(),
                    new long[] {money((BigDecimal) row[1]), money((BigDecimal) row[2])});
        }
        Map<Long, Map<Long, Long>> subsidyBySession = new HashMap<>();
        List<OrderMoney> out = new ArrayList<>();
        for (Order o : list) {
            long[] s = sums.getOrDefault(o.getId(), new long[] {0, 0});
            long subsidy = o.getCheckoutSessionId() == null ? 0
                    : subsidyBySession.computeIfAbsent(o.getCheckoutSessionId(), this::shopSubsidies)
                    .getOrDefault(o.getVendorId(), 0L);
            out.add(new OrderMoney(o.getId(), o.getOrderCode(), o.getVendorId(), o.getCustomerId(),
                    o.getCheckoutSessionId() == null ? 0 : o.getCheckoutSessionId(),
                    o.getPaymentMethod() == null ? null : o.getPaymentMethod().name(), money(o.getGrandTotal()),
                    money(o.getSubTotal()), money(o.getShippingFee()), money(o.getDiscountAmount()),
                    money(o.getPlatformDiscountAmount()), money(o.getShippingDiscountAmount()),
                    money(o.getCoinDiscountAmount()), s[0], s[1], subsidy));
        }
        return out;
    }

    /** Số tiền các đơn con của một phiên. */
    @Transactional(readOnly = true)
    public List<OrderMoney> moneyOfSession(long sessionId) {
        return moneyOf(orders.findByCheckoutSessionIdOrderByIdAsc(sessionId).stream().map(Order::getId).toList());
    }

    /** {@code vendor_id → phí ship shop tự chịu} từ ảnh chụp phiên (C3 D12; phiên cũ không có khối {@code shops} → rỗng). */
    private Map<Long, Long> shopSubsidies(long sessionId) {
        Map<Long, Long> out = new HashMap<>();
        CheckoutSession s = sessions.findById(sessionId).orElse(null);
        if (s == null || s.getCartSnapshotJson() == null) {
            return out;
        }
        try {
            JsonNode shops = json.readTree(s.getCartSnapshotJson()).path("shops");
            for (JsonNode n : shops) {
                if (n.path("free_by_shop").asBoolean(false)) {
                    long subsidy = n.path("base_shipping_fee").asLong(0) - n.path("shipping_fee").asLong(0);
                    out.put(n.path("vendor_id").asLong(), Math.max(0, subsidy));
                }
            }
        } catch (Exception e) {
            // ảnh chụp hỏng → coi như shop không chịu ship (ký quỹ vẫn cân — chỉ thiếu phần trừ của shop)
        }
        return out;
    }

    /**
     * Hãng đã chuyển tiền thu hộ, Staff đối soát xong (UC-LOG-03 luồng phụ; plan C4 D16): {@code DELIVERED → PAID} qua
     * {@code OrderLifecycleService} (audit + {@code OrderStatusChangedEvent}) rồi phát {@link OrderPaidEvent} nguồn COD
     * (C5 D7 nghe để hoàn tất ngay khi khách đã xác nhận / quá 7 ngày).
     *
     * @throws com.genie.common.error.BusinessException {@code 409 GNE-ORD-4092} khi không phải đơn COD đã giao
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void markCodRemitted(long id, OffsetDateTime at) {
        Order order = lifecycle.codRemitted(id, at);
        events.publishEvent(new OrderPaidEvent(id, order.getOrderCode(), order.getCheckoutSessionId(),
                order.getCustomerId(), order.getVendorId(), "COD", at));
    }

    static long money(BigDecimal v) {
        return v == null ? 0 : v.setScale(0, RoundingMode.HALF_UP).longValueExact();
    }
}
