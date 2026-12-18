// Đổi trạng thái đơn theo yêu cầu trả hàng (UC-SUP-01…04; plan C8 N8, bảng 3.1, D17, D24) — support gọi, order giữ luật
package com.genie.order.order.application;

import com.genie.catalog.product.application.VariantFacade;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.security.ClientInfo;
import com.genie.order.order.domain.CancelledBy;
import com.genie.order.order.domain.Order;
import com.genie.order.order.domain.OrderRepository;
import com.genie.order.order.domain.OrderStatus;
import com.genie.order.order.event.OrderCompletedEvent;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mọi chuyển trạng thái đi qua phương thức entity + {@link OrderLifecycleService#recordTransition} (nhật ký + sự kiện) —
 * không thêm cạnh mới vào {@code Order.ALLOWED}. Chạy trong transaction của support ({@code MANDATORY}) cùng yêu cầu trả
 * hàng và ký quỹ (plan C8 N1). Khóa dòng đơn trước ký quỹ như C5 (Q16).
 */
@Service
public class OrderReturnService {

    /** Lý do ghi nhật ký. */
    public static final String RETURN_REQUESTED = "RETURN_REQUESTED";
    public static final String RETURN_APPROVED = "RETURN_APPROVED";
    public static final String RETURN_CLOSED = "RETURN_CLOSED";
    public static final String RETURN_REFUNDED = "RETURN_REFUNDED";
    public static final String PARTIAL_REFUND_DUE = "PARTIAL_REFUND_DUE";

    private static final Set<OrderStatus> CANCELLED = Set.of(OrderStatus.CANCELLED, OrderStatus.CANCELLED_BY_VENDOR,
            OrderStatus.AUTO_CANCELLED);

    /** Ai thao tác (ánh xạ {@code CancelledBy} — module khác không chạm order..domain). */
    public enum Actor {
        CUSTOMER, VENDOR, SYSTEM;

        CancelledBy toDomain() {
            return CancelledBy.valueOf(name());
        }
    }

    /** Một dòng trả về kho (hàng hoàn đã về shop). */
    public record Restock(long variantId, int quantity) {
    }

    private final OrderRepository orders;
    private final OrderLifecycleService lifecycle;
    private final OrderEscrowGateway escrow;
    private final VariantFacade variants;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public OrderReturnService(OrderRepository orders, OrderLifecycleService lifecycle, OrderEscrowGateway escrow,
                              VariantFacade variants, ApplicationEventPublisher events, Clock clock) {
        this.orders = orders;
        this.lifecycle = lifecycle;
        this.escrow = escrow;
        this.variants = variants;
        this.events = events;
        this.clock = clock;
    }

    /** Khách mở yêu cầu (D5): {@code DELIVERED / PAID (COD) / PARTIALLY_REFUNDED → RETURN_REQUESTED}. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void openReturn(long orderId, long customerId, ClientInfo client) {
        Order o = lock(orderId);
        OrderStatus from = o.getStatus();
        try {
            o.requestReturn();
        } catch (IllegalStateException e) {
            throw new BusinessException(ErrorCode.REFUND_NOT_ALLOWED);
        }
        orders.save(o);
        lifecycle.recordTransition(o, from, CancelledBy.CUSTOMER, customerId, RETURN_REQUESTED,
                OffsetDateTime.now(clock), client);
    }

    /** Shop / cron / sàn duyệt (D6, D8, D14): {@code RETURN_REQUESTED → RETURN_APPROVED}; đã duyệt (phán quyết lại) → giữ. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void approveReturn(long orderId, Actor actor, Long actorUserId, ClientInfo client) {
        Order o = lock(orderId);
        if (o.getStatus() == OrderStatus.RETURN_APPROVED) {
            return;
        }
        OrderStatus from = o.getStatus();
        o.approveReturn();
        orders.save(o);
        lifecycle.recordTransition(o, from, actor.toDomain(), actorUserId, RETURN_APPROVED, OffsetDateTime.now(clock),
                client);
    }

    /**
     * Yêu cầu đóng không hoàn tiền (D8, D14 {@code DENY}; ENTITY 8.1): {@code RETURN_REQUESTED → RETURN_REJECTED → COMPLETED};
     * {@code RETURN_APPROVED → COMPLETED} (khách không gửi hàng hoàn). Không giải ngân ở đây — ký quỹ đã về {@code HELD},
     * {@code EscrowReleaseJob} giải ngân khi tới {@code release_eligible_at}.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void closeReturnWithoutRefund(long orderId, Actor actor, Long actorUserId, String reason,
                                         ClientInfo client) {
        Order o = lock(orderId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (o.getStatus() == OrderStatus.RETURN_REQUESTED) {
            o.rejectReturn();
            lifecycle.recordTransition(o, OrderStatus.RETURN_REQUESTED, actor.toDomain(), actorUserId, reason, now, client);
        }
        if (o.getStatus() != OrderStatus.RETURN_REJECTED && o.getStatus() != OrderStatus.RETURN_APPROVED) {
            orders.save(o);
            return;
        }
        OrderStatus from = o.getStatus();
        o.complete(now);
        orders.save(o);
        lifecycle.recordTransition(o, from, actor.toDomain(), actorUserId, RETURN_CLOSED, now, client);
        events.publishEvent(new OrderCompletedEvent(o.getId(), o.getOrderCode(), o.getCustomerId(), o.getVendorId(), now,
                RETURN_CLOSED, false));
    }

    /**
     * Hoàn xong một yêu cầu (D12): {@code RETURN_APPROVED → REFUNDED / PARTIALLY_REFUNDED} (cộng dồn {@code refundedAmount}),
     * trả các món đã nhận về kho. Hoàn một phần mà đã quá hạn 7 ngày kể từ lúc giao (yêu cầu kéo dài) → hoàn tất + giải
     * ngân phần còn lại ngay (D24) — người gọi đã đưa ký quỹ về {@code HELD}. Trả trạng thái đơn sau cùng.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public String recordReturnRefund(long orderId, BigDecimal amount, List<Restock> restock, ClientInfo client) {
        Order o = lock(orderId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        OrderStatus from = o.getStatus();
        o.markRefunded(amount);
        orders.save(o);
        for (Restock r : restock) {
            if (r.quantity() > 0 && !variants.restock(r.variantId(), r.quantity())) {
                throw new IllegalStateException("Không trả được hàng về biến thể " + r.variantId());
            }
        }
        lifecycle.recordTransition(o, from, CancelledBy.SYSTEM, null, RETURN_REFUNDED, now, client);
        if (o.getStatus() == OrderStatus.PARTIALLY_REFUNDED && o.getDeliveredAt() != null
                && !o.getDeliveredAt().plus(lifecycle.autoCompleteAfter()).isAfter(now)
                && escrow.of(orderId).map(OrderEscrowGateway.EscrowView::held).orElse(false)) {
            o.complete(now);
            orders.save(o);
            boolean released = escrow.releaseNow(orderId, now);
            lifecycle.recordTransition(o, OrderStatus.PARTIALLY_REFUNDED, CancelledBy.SYSTEM, null, PARTIAL_REFUND_DUE,
                    now, client);
            events.publishEvent(new OrderCompletedEvent(o.getId(), o.getOrderCode(), o.getCustomerId(), o.getVendorId(),
                    now, PARTIAL_REFUND_DUE, released));
        }
        return o.getStatus().name();
    }

    /**
     * Hoàn tiền đơn đã hủy / hãng hoàn hàng về shop (D17): đơn hủy là trạng thái cuối → chỉ ghi {@code refundedAmount};
     * {@code RETURNED_TO_VENDOR → REFUNDED}. Không trả kho (C4 / C5 đã trả lúc hủy / nhận hàng hoàn).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public String recordCancellationRefund(long orderId, BigDecimal amount, ClientInfo client) {
        Order o = lock(orderId);
        if (CANCELLED.contains(o.getStatus())) {
            o.recordRefundAfterCancel(amount);
            orders.save(o);
            return o.getStatus().name();
        }
        OrderStatus from = o.getStatus();
        o.markRefunded(amount);
        orders.save(o);
        lifecycle.recordTransition(o, from, CancelledBy.SYSTEM, null, RETURN_REFUNDED, OffsetDateTime.now(clock), client);
        return o.getStatus().name();
    }

    /** Khóa dòng đơn trước khi support khóa ký quỹ (cùng thứ tự đơn → ký quỹ với C5 — tránh khóa chéo). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockOrder(long orderId) {
        lock(orderId);
    }

    private Order lock(long orderId) {
        return orders.lockById(orderId).orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
    }
}
