package com.genie.order.order.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.genie.common.audit.AuditLogger;
import com.genie.common.domain.PaymentMethod;
import com.genie.common.error.BusinessException;
import com.genie.common.security.ClientInfo;
import com.genie.notification.admin.application.AdminInboxFacade;
import com.genie.notification.admin.application.StaffAlertKind;
import com.genie.notification.inbox.application.NotificationFacade;
import com.genie.order.checkout.application.CheckoutCompensation;
import com.genie.order.order.domain.Order;
import com.genie.order.order.domain.OrderRepository;
import com.genie.order.order.domain.OrderStatus;
import com.genie.order.order.event.OrderStatusChangedEvent;
import com.genie.order.reservation.application.ReservationService;
import com.genie.shipping.shipment.event.ShipmentStatusChangedEvent;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

/** Bảng chuyển của OrderLifecycleService (plan C4 H02.05; plan sửa C4 S05). */
class OrderLifecycleTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T12:00:00Z"), ZoneOffset.UTC);
    private final OffsetDateTime now = OffsetDateTime.now(clock);
    private final OrderRepository orders = mock(OrderRepository.class);
    private final CancellationRefunds refunds = mock(CancellationRefunds.class);
    private final ReservationService reservations = mock(ReservationService.class);
    private final AdminInboxFacade staffInbox = mock(AdminInboxFacade.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final CheckoutCompensation compensation = mock(CheckoutCompensation.class);
    private final OrderLifecycleService lifecycle = new OrderLifecycleService(refunds, compensation, reservations,
            mock(NotificationFacade.class), staffInbox, orders, mock(AuditLogger.class), clock, events);
    private final ClientInfo client = ClientInfo.system();

    private Order order(PaymentMethod method, OrderStatus status) {
        var order = Order.builder().id(1L).vendorId(2L).customerId(3L).orderCode("TR-test").paymentMethod(method)
                .status(status).createdAt(now.minusHours(30)).build();
        when(orders.lockForVendor(1L, 2L)).thenReturn(Optional.of(order));
        when(orders.lockById(1L)).thenReturn(Optional.of(order));
        return order;
    }

    private ShipmentStatusChangedEvent shipment(String status) {
        return new ShipmentStatusChangedEvent(9, 1, "OUTBOUND", null, "GHN-1", status, now);
    }

    @Test
    void confirmTwiceThenPrepare() {
        var order = order(PaymentMethod.COD, OrderStatus.PENDING_PAYMENT);
        lifecycle.confirm(2, 1, client);
        lifecycle.confirm(2, 1, client);
        verify(events, times(1)).publishEvent(any(Object.class));
        lifecycle.prepare(2, 1, client);
        assertEquals(OrderStatus.PREPARING, order.getStatus());
        assertEquals(now.plusHours(24), order.getShippingExpectedAt());
    }

    @Test
    void rejectPaidOnlineRequestsRefundAndRestocksOnce() {
        var order = order(PaymentMethod.VNPAY, OrderStatus.PAID);
        lifecycle.reject(2, 1, OrderLifecycleService.Reason.OUT_OF_STOCK, null, client);
        assertEquals(OrderStatus.CANCELLED_BY_VENDOR, order.getStatus());
        assertEquals("VENDOR", order.getCancelledBy());
        assertThrows(BusinessException.class,
                () -> lifecycle.reject(2, 1, OrderLifecycleService.Reason.WRONG_PRICE, null, client));
        verify(refunds).refund(1, "OUT_OF_STOCK");
        verify(reservations).restoreOrder(1, now);
        verify(compensation).onOrderCancelled(1);
    }

    @Test
    void rejectCodPublishesCodCancellationForEscrowAndSkipsRefund() {
        order(PaymentMethod.COD, OrderStatus.PENDING_PAYMENT);
        lifecycle.reject(2, 1, OrderLifecycleService.Reason.OTHER, "Hết màu", client);
        var event = ArgumentCaptor.forClass(Object.class);
        verify(events).publishEvent(event.capture());
        var changed = (OrderStatusChangedEvent) event.getValue();
        assertEquals("CANCELLED_BY_VENDOR", changed.status());
        assertTrue(changed.cod());
        verify(refunds, never()).refund(any(Long.class), anyString());
    }

    @Test
    void rejectNeedsNoteForOtherAndIsBlockedWhileHandingOver() {
        var order = order(PaymentMethod.COD, OrderStatus.PREPARING);
        assertThrows(BusinessException.class,
                () -> lifecycle.reject(2, 1, OrderLifecycleService.Reason.OTHER, " ", client));
        order.setShipmentClaimUntil(now.plusMinutes(1));
        assertThrows(BusinessException.class,
                () -> lifecycle.reject(2, 1, OrderLifecycleService.Reason.OUT_OF_STOCK, null, client));
        assertEquals(OrderStatus.PREPARING, order.getStatus());
    }

    @Test
    void reconciledCodAndUnpaidOnlineCannotEnterFulfillment() {
        for (var method : new PaymentMethod[]{PaymentMethod.COD, PaymentMethod.VNPAY}) {
            order(method, method == PaymentMethod.COD ? OrderStatus.PAID : OrderStatus.PENDING_PAYMENT);
            assertThrows(BusinessException.class, () -> lifecycle.confirm(2, 1, client));
        }
    }

    @Test
    void otherSellerCannotAccessOrder() {
        order(PaymentMethod.COD, OrderStatus.CONFIRMED);
        assertThrows(BusinessException.class, () -> lifecycle.prepare(4, 1, client));
        verifyNoInteractions(events);
    }

    @Test
    void autoConfirmMarksFlagButSkipsFreshOrAlreadyHandledOrders() {
        var order = order(PaymentMethod.COD, OrderStatus.PENDING_PAYMENT);
        lifecycle.autoConfirm(1, now.minusHours(24));
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        assertTrue(order.isAutoConfirmed());

        var fresh = order(PaymentMethod.COD, OrderStatus.PENDING_PAYMENT);
        fresh.setCreatedAt(now.minusHours(23));
        lifecycle.autoConfirm(1, now.minusHours(24));
        assertEquals(OrderStatus.PENDING_PAYMENT, fresh.getStatus());

        var cancelled = order(PaymentMethod.COD, OrderStatus.CANCELLED);
        lifecycle.autoConfirm(1, now.minusHours(24));
        assertEquals(OrderStatus.CANCELLED, cancelled.getStatus());
    }

    @Test
    void missedPickupWebhookStillReachesDelivered() {
        var order = order(PaymentMethod.COD, OrderStatus.READY_FOR_PICKUP);
        lifecycle.applyShipmentStatus(shipment("DELIVERED"));
        assertEquals(OrderStatus.DELIVERED, order.getStatus());
        assertEquals(now, order.getDeliveredAt());
    }

    @Test
    void failedDeliveryCanBeRetriedOrReturned() {
        var order = order(PaymentMethod.VNPAY, OrderStatus.DELIVERING);
        lifecycle.applyShipmentStatus(shipment("FAILED"));
        assertEquals(OrderStatus.DELIVERY_FAILED, order.getStatus());
        lifecycle.applyShipmentStatus(shipment("OUT_FOR_DELIVERY"));
        assertEquals(OrderStatus.DELIVERING, order.getStatus());
        lifecycle.applyShipmentStatus(shipment("RETURNED"));   // hãng nhảy thẳng tới "đã hoàn"
        assertEquals(OrderStatus.RETURNED_TO_VENDOR, order.getStatus());
        verify(refunds).refund(1, "DELIVERY_FAILED_RETURNED");
        verify(reservations).restoreOrder(1, now);
    }

    @Test
    void lostShipmentAlertsStaffAndKeepsOrder() {
        var order = order(PaymentMethod.COD, OrderStatus.DELIVERING);
        lifecycle.applyShipmentStatus(shipment("LOST"));
        assertEquals(OrderStatus.DELIVERING, order.getStatus());
        verify(staffInbox).raise(eq(StaffAlertKind.SYSTEM_ALERT), anyString(), anyString(), any());
    }

    @Test
    void codRemittedOnlyFromDeliveredCod() {
        var order = order(PaymentMethod.COD, OrderStatus.DELIVERED);
        lifecycle.codRemitted(1, now);
        assertEquals(OrderStatus.PAID, order.getStatus());
        assertEquals(now, order.getFundedAt());
        order(PaymentMethod.VNPAY, OrderStatus.DELIVERED);
        assertThrows(BusinessException.class, () -> lifecycle.codRemitted(1, now));
        var notDelivered = order(PaymentMethod.COD, OrderStatus.DELIVERING);
        assertThrows(BusinessException.class, () -> lifecycle.codRemitted(1, now));
        assertNull(notDelivered.getFundedAt());
    }
}
