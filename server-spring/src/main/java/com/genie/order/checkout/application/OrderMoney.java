// Số tiền của một đơn con cho ký quỹ / sổ cái (UC-PAY-05; plan C3 D4, D12) — DTO của OrderPaymentFacade
package com.genie.order.checkout.application;

/**
 * Đã chụp lúc đặt hàng (C2), đơn vị VND nguyên. {@code gross} = Σ {@code order_items.gross_amount} (tiền hàng sau voucher
 * shop), {@code commission} = Σ {@code commission_amount}, {@code shopShippingSubsidy} = phí ship shop tự chịu khi đơn đạt
 * ngưỡng freeship của shop (= phí hãng − phí khách trả; 0 khi không freeship). Đẳng thức (C2 tính {@code grandTotal}):
 * {@code grandTotal + platformDiscount + shippingDiscount + coinDiscount = gross + shippingFee}.
 */
public record OrderMoney(long orderId, String orderCode, long vendorUserId, long customerId, long checkoutSessionId,
                         String paymentMethod, long grandTotal, long subTotal, long shippingFee, long shopDiscount,
                         long platformDiscount, long shippingDiscount, long coinDiscount, long gross, long commission,
                         long shopShippingSubsidy) {
}
