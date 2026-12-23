// Đối chiếu phí hãng vận chuyển của một đơn với sổ cái (policy 5.2, 10.3, 10.5; plan 2026-12-22 P06.03–P06.05)
package com.genie.payment.escrow.application;

import com.genie.payment.escrow.domain.EscrowLedger;
import com.genie.payment.ledger.application.LedgerGroup;
import com.genie.payment.ledger.application.LedgerPoster;
import com.genie.payment.ledger.domain.FinancialEventType;
import com.genie.payment.ledger.domain.LedgerAccount;
import com.genie.payment.wallet.application.VendorDebts;
import java.math.BigDecimal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gọi khi ký quỹ của đơn đóng (giải ngân, hoàn hết, COD không thu được tiền), <b>sau</b> khi đã ghi phần khách và shop
 * chịu. Số {@code SHIPPING_PAYABLE} của đơn phải bằng tổng phí hãng thu; phần chưa ai chịu là của sàn:
 * Nợ {@code MARKETING_EXPENSE} / Có {@code SHIPPING_PAYABLE} ({@code FREESHIP_COST}). Nhờ vậy một chỗ bao hết: ship vượt
 * mức shop chịu, lượt hoàn về, giao lại nhiều lần, phí thật lệch phí báo lúc đặt (thấp hơn thì ghi ngược lại).
 *
 * <p>Phí hãng: mỗi vận đơn một lượt; vận đơn chiều đi bị hoàn về tính hai lượt; vận đơn trả hàng chưa lấy hàng thì chưa
 * tính tiền. Vận đơn không có phí thật → dùng phí báo lúc đặt. Đọc thẳng bảng {@code shipment_trackings} (read-model).
 */
@Component
class ShippingCostLedger {

    private final JdbcTemplate jdbc;
    private final LedgerPoster ledger;
    private final VendorDebts debts;

    ShippingCostLedger(JdbcTemplate jdbc, LedgerPoster ledger, VendorDebts debts) {
        this.jdbc = jdbc;
        this.ledger = ledger;
        this.debts = debts;
    }

    /**
     * Thu phí ship trả hàng của shop (policy 11.4) theo thứ tự ký quỹ ({@code fromEscrow}) → ví → ghi nợ. Có
     * {@code SHIPPING_PAYABLE} phần nợ hãng chưa ghi; phần còn lại là ship sàn đã chịu lúc tiền vào hoặc vừa hoàn khách nên
     * Có {@code MARKETING_EXPENSE}. Gọi trước {@link #settle}.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    void chargeVendor(EscrowLedger e, String orderCode, BigDecimal fromEscrow) {
        BigDecimal charge = e.getReturnShippingCharge();
        if (charge.signum() == 0) {
            return;
        }
        VendorDebts.Collected c = debts.collectReturnShipping(e.getVendorId(), e.getOrderId(), orderCode,
                charge.subtract(fromEscrow));
        BigDecimal toCarrier = carrierTotal(e, false).subtract(posted(e)).max(BigDecimal.ZERO).min(charge);
        ledger.post(LedgerGroup.of(orderCode).order(e.getOrderId()).vendor(e.getVendorId())
                .debit(FinancialEventType.FREESHIP_COST, LedgerAccount.ESCROW_LIABILITY, fromEscrow)
                .debit(FinancialEventType.FREESHIP_COST, LedgerAccount.VENDOR_PAYABLE, c.fromWallet())
                .debit(FinancialEventType.FREESHIP_COST, LedgerAccount.VENDOR_RECEIVABLE, c.owed())
                .credit(FinancialEventType.FREESHIP_COST, LedgerAccount.SHIPPING_PAYABLE, toCarrier)
                .credit(FinancialEventType.FREESHIP_COST, LedgerAccount.MARKETING_EXPENSE, charge.subtract(toCarrier))
                .build());
    }

    /** Phí mọi lượt giao đi (giao lại cũng tính), không gồm lượt hãng hoàn hàng về. */
    BigDecimal outboundFees(EscrowLedger e) {
        BigDecimal quoted = quoted(e);
        return jdbc.queryForObject("""
                SELECT CASE WHEN count(*) = 0 THEN ? ELSE sum(coalesce(nullif(shipping_fee_actual, 0), ?)) END
                FROM shipment_trackings WHERE order_id = ? AND direction = 'OUTBOUND'
                """, BigDecimal.class, quoted, quoted, e.getOrderId());
    }

    /** Phí một lượt trả hàng: vận đơn chiều về của yêu cầu, chưa có thì ước bằng lượt giao gần nhất. */
    BigDecimal returnLegFee(EscrowLedger e, long refundRequestId) {
        return jdbc.queryForObject("""
                SELECT coalesce(
                    (SELECT nullif(shipping_fee_actual, 0) FROM shipment_trackings
                      WHERE refund_request_id = ? AND direction = 'RETURN'),
                    (SELECT nullif(shipping_fee_actual, 0) FROM shipment_trackings
                      WHERE order_id = ? AND direction = 'OUTBOUND' ORDER BY id DESC LIMIT 1), ?)
                """, BigDecimal.class, refundRequestId, e.getOrderId(), quoted(e));
    }

    private static BigDecimal quoted(EscrowLedger e) {
        return e.getPlatformShippingFee().add(e.getShopShippingSubsidy());
    }

    /** @param returnedToShop hàng không tới tay khách và đã về shop — chỉ dùng khi đơn không có vận đơn nào để đọc */
    @Transactional(propagation = Propagation.MANDATORY)
    void settle(EscrowLedger e, String orderCode, boolean returnedToShop) {
        BigDecimal gap = carrierTotal(e, returnedToShop).subtract(posted(e));
        if (gap.signum() == 0) {
            return;
        }
        LedgerGroup.Builder g = LedgerGroup.of(orderCode).order(e.getOrderId()).vendor(e.getVendorId());
        if (gap.signum() > 0) {
            g.debit(FinancialEventType.FREESHIP_COST, LedgerAccount.MARKETING_EXPENSE, gap)
                    .credit(FinancialEventType.FREESHIP_COST, LedgerAccount.SHIPPING_PAYABLE, gap);
        } else {
            g.debit(FinancialEventType.FREESHIP_COST, LedgerAccount.SHIPPING_PAYABLE, gap.negate())
                    .credit(FinancialEventType.FREESHIP_COST, LedgerAccount.MARKETING_EXPENSE, gap.negate());
        }
        ledger.post(g.build());
    }

    /** Tổng phí hãng thu cho mọi lượt vận chuyển của đơn. */
    private BigDecimal carrierTotal(EscrowLedger e, boolean returnedToShop) {
        BigDecimal quoted = quoted(e);
        return jdbc.queryForObject("""
                SELECT coalesce(sum(coalesce(nullif(shipping_fee_actual, 0), ?)
                                    * CASE WHEN direction = 'OUTBOUND' AND status = 'RETURNED' THEN 2 ELSE 1 END), 0)
                       + CASE WHEN count(*) FILTER (WHERE direction = 'OUTBOUND') = 0 THEN ? ELSE 0 END
                FROM shipment_trackings st
                WHERE order_id = ? AND NOT (direction = 'RETURN' AND status = 'AWAITING_PICKUP' AND NOT EXISTS (
                      SELECT 1 FROM refund_requests r WHERE r.id = st.refund_request_id AND r.return_received_at IS NOT NULL))
                """, BigDecimal.class, quoted, returnedToShop ? quoted.add(quoted) : quoted, e.getOrderId());
    }

    /** Phần đã ghi nợ hãng: lúc tiền vào ({@code ESCROW_IN}, đọc từ ký quỹ) + các bút toán sau đó. */
    private BigDecimal posted(EscrowLedger e) {
        BigDecimal later = jdbc.queryForObject("""
                SELECT coalesce(sum(credit - debit), 0) FROM financial_ledger
                WHERE order_id = ? AND account = 'SHIPPING_PAYABLE' AND event_type <> 'ESCROW_IN'
                """, BigDecimal.class, e.getOrderId());
        return e.isUnfunded() ? later : later.add(e.getPlatformShippingFee());
    }
}
