// Công thức ký quỹ một đơn con (UC-PAY-05 b2–4; ENTITY 6.3, 6.7 f; plan C3 D12, E04.01)
package com.genie.payment.escrow.application;

import com.genie.order.checkout.application.OrderMoney;

/**
 * Đọc số đã chụp ở {@code order_items} lúc đặt hàng (không tính lại tỷ lệ hoa hồng):
 * <ul>
 *   <li>{@code gross} = Σ {@code gross_amount} (tiền hàng sau voucher shop);</li>
 *   <li>{@code commission} = Σ {@code commission_amount} (mỗi dòng theo ngành của sản phẩm đó);</li>
 *   <li>{@code shopShippingSubsidy} = phí ship shop tự chịu (freeship của shop), không vượt {@code gross − commission};
 *       phần vượt sàn chịu, ghi sổ lúc đóng ký quỹ ({@link ShippingCostLedger});</li>
 *   <li>{@code net} = {@code gross − commission − shopShippingSubsidy} — tiền shop nhận khi giải ngân.</li>
 * </ul>
 * Voucher sàn / freeship / Điểm do sàn chịu → không trừ vào {@code net}; sàn bù vào ký quỹ lúc tiền vào
 * ({@link #platformBorne}) nên {@code fundedGross} (khách trả + sàn bù − phí ship) luôn bằng {@code gross}.
 */
public record EscrowAmounts(long gross, long commission, long platformShippingFee, long shopShippingSubsidy, long net,
                            long platformVoucher, long freeship, long coin, long customerPaid) {

    public static EscrowAmounts of(OrderMoney m) {
        long commission = Math.min(Math.max(0, m.commission()), Math.max(0, m.gross()));
        long subsidy = Math.min(Math.max(0, m.shopShippingSubsidy()), m.gross() - commission);
        long net = m.gross() - commission - subsidy;
        return new EscrowAmounts(m.gross(), commission, m.shippingFee(), subsidy, net, m.platformDiscount(),
                m.shippingDiscount(), m.coinDiscount(), m.grandTotal());
    }

    /** Phần sàn tài trợ: voucher sàn + freeship + Điểm. */
    public long platformBorne() {
        return platformVoucher + freeship + coin;
    }

    /** Tiền hàng đã có trong ký quỹ khi khách trả đủ: khách trả + sàn bù − phí ship (= {@code gross} nếu số liệu khớp). */
    public long fundedGross() {
        return customerPaid + platformBorne() - platformShippingFee;
    }

    /** Đẳng thức của C2: khách trả + sàn bù = tiền hàng + phí ship. Sai → dữ liệu đơn hỏng, không ghi sổ. */
    public boolean balances() {
        return customerPaid + platformBorne() == gross + platformShippingFee;
    }
}
