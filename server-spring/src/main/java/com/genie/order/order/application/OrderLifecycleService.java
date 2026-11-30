package com.genie.order.order.application;

import com.genie.common.audit.*;
import com.genie.common.error.*;
import com.genie.common.security.ClientInfo;
import com.genie.order.order.domain.*;
import com.genie.order.order.event.OrderStatusChangedEvent;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class OrderLifecycleService {
    private final CancellationRefunds refunds;
    private final com.genie.order.checkout.application.CheckoutCompensation compensation;
    private final com.genie.order.reservation.application.ReservationService reservations;
    private final com.genie.notification.inbox.application.NotificationFacade notifications;
    private final OrderRepository orders;
    private final AuditLogger audit;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public void confirm(long vendorId, long id, ClientInfo client) {
        confirm(owned(vendorId, id), false, client);
    }

    void confirm(Order order, boolean automatic, ClientInfo client) {
        var previous = order.getStatus();
        if (previous == OrderStatus.CONFIRMED) return;
        if (previous != (order.getPaymentMethod() == com.genie.common.domain.PaymentMethod.COD
                ? OrderStatus.PENDING_PAYMENT : OrderStatus.PAID)) throw invalidStep();
        order.confirmByVendor();
        var now = OffsetDateTime.now(clock);
        order.setConfirmedAt(now);
        order.setAutoConfirmed(automatic);
        notify(order.getCustomerId(), order, "Đơn hàng đã được xác nhận", "Shop sẽ chuẩn bị hàng");
        if (automatic) notify(order.getVendorId(), order, "Sàn đã tự xác nhận đơn", "Đã hết hạn 24 giờ");
        changed(order, previous, now, automatic ? AuditActor.SYSTEM : audit.resolve(order.getVendorId()), client);
    }

    public enum Reason { OUT_OF_STOCK, WRONG_PRICE, CANNOT_DELIVER_AREA, OTHER }

    public void reject(long vendorId, long id, Reason reason, String note, ClientInfo client) {
        var order = owned(vendorId, id);
        var previous = order.getStatus();
        boolean cod = order.getPaymentMethod() == com.genie.common.domain.PaymentMethod.COD;
        if (reason == Reason.OTHER && (note == null || note.isBlank()))
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "Cần ghi chú cho lý do khác.");
        boolean fresh = previous == (cod ? OrderStatus.PENDING_PAYMENT : OrderStatus.PAID);
        if (order.getShipmentClaimUntil() != null && order.getShipmentClaimUntil().isAfter(OffsetDateTime.now(clock))) throw invalidStep();
        if (!fresh && previous != OrderStatus.CONFIRMED && previous != OrderStatus.PREPARING) throw invalidStep();
        var now = OffsetDateTime.now(clock);
        order.cancel(OrderStatus.CANCELLED_BY_VENDOR);
        order.setCancelledAt(now);
        order.setCancelledBy("VENDOR");
        order.setCancelReason(note == null || note.isBlank() ? reason.name() : reason.name() + " — " + note.strip());
        reservations.restoreOrder(id, now);
        compensation.onOrderCancelled(id);
        if (!cod) refunds.refund(id, order.getCancelReason());
        changed(order, previous, now, audit.resolve(vendorId), client);
        notify(order.getCustomerId(), order, "Shop đã từ chối đơn", order.getCancelReason());
    }

    private void notify(long userId, Order order, String title, String detail) {
        notifications.send(com.genie.notification.inbox.application.NotificationCommand.of(userId,
                com.genie.notification.inbox.application.NotificationKind.ORDER_STATUS_CHANGED, title,
                order.getOrderCode() + " — " + detail,
                com.genie.notification.inbox.application.NotificationLink.of("ORDER", order.getId())));
    }

    public void prepare(long vendorId, long id, ClientInfo client) {
        var order = owned(vendorId, id);
        if (order.getStatus() != OrderStatus.CONFIRMED) throw invalidStep();
        order.startPreparing();
        var now = OffsetDateTime.now(clock);
        order.setShippingExpectedAt(now.plusHours(24));
        changed(order, OrderStatus.CONFIRMED, now, audit.resolve(vendorId), client);
    }

    @org.springframework.context.event.EventListener
    public void applyShipmentStatus(com.genie.shipping.shipment.event.ShipmentStatusChangedEvent event) {
        Order order = orders.lockById(event.orderId()).orElseThrow();
        var at = event.occurredAt();
        String next = event.status();
        if (next.equals("LOST") || next.equals("AWAITING_PICKUP")) return;
        // A later carrier update can be the first one received after a missed pickup.
        if (order.getStatus() == OrderStatus.READY_FOR_PICKUP) {
            systemStep(order, at, order::startDelivering);
            notify(order.getCustomerId(), order, "Đơn đang được giao", "Hãng đã nhận hàng");
        }
        boolean retry = next.equals("OUT_FOR_DELIVERY") || next.equals("DELIVERED");
        if (retry && order.getStatus() == OrderStatus.DELIVERY_FAILED) systemStep(order, at, order::retryDelivery);
        boolean returning = next.equals("RETURNING") || next.equals("RETURNED");
        if ((next.equals("FAILED") || returning) && order.getStatus() == OrderStatus.DELIVERING) {
            systemStep(order, at, order::markDeliveryFailed);
            notify(order.getCustomerId(), order, "Giao hàng thất bại", "Vui lòng giữ liên lạc");
        }
        if (returning && order.getStatus() == OrderStatus.DELIVERY_FAILED) systemStep(order, at, order::startReturning);
        if (next.equals("RETURNED") && order.getStatus() == OrderStatus.RETURNING) {
            systemStep(order, at, order::markReturnedToVendor);
            reservations.restoreOrder(order.getId(), at);
            if (order.getPaymentMethod() != com.genie.common.domain.PaymentMethod.COD)
                refunds.refund(order.getId(), "DELIVERY_FAILED_RETURNED");
        }
        if (next.equals("DELIVERED") && order.getStatus() == OrderStatus.DELIVERING) {
            systemStep(order, at, () -> order.markDelivered(at));
            notify(order.getCustomerId(), order, "Giao hàng thành công", "Vui lòng xác nhận đã nhận hàng");
        }
    }

    private void systemStep(Order order, OffsetDateTime time, Runnable transition) {
        var previous = order.getStatus();
        transition.run();
        changed(order, previous, time, AuditActor.SYSTEM, ClientInfo.system());
    }

    public void handedOver(long vendor, long id, String trackingCode, ClientInfo client) {
        var order = owned(vendor, id);
        order.readyForPickup();
        var now = OffsetDateTime.now(clock);
        order.setReadyForPickupAt(now);
        order.setShipmentClaimUntil(null);
        order.setGhnOrderCode(trackingCode);
        changed(order, OrderStatus.PREPARING, now, audit.resolve(vendor), client);
        notify(order.getCustomerId(), order, "Đã giao cho ĐVVC", trackingCode);
    }

    private Order owned(long vendorId, long id) {
        return orders.lockForVendor(id, vendorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SELLER_ORDER_NOT_FOUND));
    }

    private BusinessException invalidStep() {
        return new BusinessException(ErrorCode.ORDER_CANNOT_CANCEL, "Trạng thái đơn hàng không phù hợp.");
    }

    private void changed(Order order, OrderStatus previous, OffsetDateTime now, AuditActor actor, ClientInfo client) {
        audit.record(AuditAction.ORDER_STATUS_CHANGED, actor, order.getId().toString(),
                Map.of("from", previous.name(), "to", order.getStatus().name(), "order_code", order.getOrderCode()),
                client, true);
        events.publishEvent(new OrderStatusChangedEvent(order.getId(), order.getOrderCode(), order.getCustomerId(),
                order.getVendorId(), previous.name(), order.getStatus().name(), now));
    }
}
