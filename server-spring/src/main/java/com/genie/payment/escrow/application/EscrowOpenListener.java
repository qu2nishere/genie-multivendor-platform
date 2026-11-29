// Ký quỹ đơn COD tạo cùng lúc đặt hàng (UC-PAY-05 tác nhân "COD kích hoạt khi tạo đơn ở UC-ORD-07"; plan C3 D11, E04.03)
package com.genie.payment.escrow.application;

import com.genie.order.checkout.application.OrderMoney;
import com.genie.order.checkout.application.OrderPaymentFacade;
import com.genie.order.checkout.event.CheckoutCreatedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Nghe {@link CheckoutCreatedEvent} <b>đồng bộ</b> — chạy trong chính transaction đặt hàng (rollback đặt hàng thì không có
 * ký quỹ). Online chưa tạo: ký quỹ online sinh khi thanh toán thành công ({@code EscrowFacade.holdOnline}).
 */
@Component
public class EscrowOpenListener {

    private final OrderPaymentFacade orders;
    private final EscrowFacade escrow;

    public EscrowOpenListener(OrderPaymentFacade orders, EscrowFacade escrow) {
        this.orders = orders;
        this.escrow = escrow;
    }

    @EventListener
    public void onCheckoutCreated(CheckoutCreatedEvent e) {
        if (!"COD".equals(e.paymentMethod())) {
            return;
        }
        for (OrderMoney m : orders.moneyOf(e.orderIds())) {
            escrow.openCod(m);
        }
    }
}
