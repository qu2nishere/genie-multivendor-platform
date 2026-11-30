package com.genie.order.order.application;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.genie.common.audit.AuditLogger;
import com.genie.common.domain.PaymentMethod;
import com.genie.common.error.BusinessException;
import com.genie.common.security.ClientInfo;
import com.genie.notification.inbox.application.NotificationFacade;
import com.genie.order.checkout.application.CheckoutCompensation;
import com.genie.order.order.domain.*;
import com.genie.order.reservation.application.ReservationService;
import java.time.*;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

class OrderLifecycleTest {
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T12:00:00Z"), ZoneOffset.UTC);
    private final OrderRepository orders = mock(OrderRepository.class);
    private final CancellationRefunds refunds = mock(CancellationRefunds.class);
    private final ReservationService reservations = mock(ReservationService.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final OrderLifecycleService lifecycle = new OrderLifecycleService(refunds, mock(CheckoutCompensation.class),
            reservations, mock(NotificationFacade.class), orders, mock(AuditLogger.class), clock, events);
    private final ClientInfo client = ClientInfo.system();

    private Order order(PaymentMethod method, OrderStatus status) {
        var order = Order.builder().id(1L).vendorId(2L).customerId(3L).orderCode("TR-test").paymentMethod(method)
                .status(status).build();
        when(orders.lockForVendor(1L, 2L)).thenReturn(Optional.of(order));
        return order;
    }

    @Test void confirmTwiceThenPrepare() {
        var order = order(PaymentMethod.COD, OrderStatus.PENDING_PAYMENT);
        lifecycle.confirm(2,1,client);
        lifecycle.confirm(2,1,client);
        verify(events).publishEvent(any(Object.class));
        lifecycle.prepare(2,1,client);
        assertEquals(OrderStatus.PREPARING, order.getStatus());
        assertEquals(OffsetDateTime.now(clock).plusHours(24), order.getShippingExpectedAt());
    }

    @Test void rejectPaidOnlineRequestsRefundAndRestocksOnce() {
        var order = order(PaymentMethod.VNPAY, OrderStatus.PAID);
        lifecycle.reject(2,1,OrderLifecycleService.Reason.OUT_OF_STOCK,null,client);
        assertEquals(OrderStatus.CANCELLED_BY_VENDOR, order.getStatus());
        assertThrows(BusinessException.class, () -> lifecycle.reject(2,1,OrderLifecycleService.Reason.OTHER,null,client));
        verify(refunds).refund(1,"OUT_OF_STOCK");
        verify(reservations).restoreOrder(1, OffsetDateTime.now(clock));
    }

    @Test void reconciledCodAndUnpaidOnlineCannotEnterFulfillment() {
        for (var method : new PaymentMethod[]{PaymentMethod.COD, PaymentMethod.VNPAY}) {
            order(method, method == PaymentMethod.COD ? OrderStatus.PAID : OrderStatus.PENDING_PAYMENT);
            assertThrows(BusinessException.class, () -> lifecycle.confirm(2,1,client));
        }
    }

    @Test void otherSellerCannotAccessOrder() {
        order(PaymentMethod.COD, OrderStatus.CONFIRMED);
        assertThrows(BusinessException.class, () -> lifecycle.prepare(4,1,client));
        verifyNoInteractions(events);
    }
}
