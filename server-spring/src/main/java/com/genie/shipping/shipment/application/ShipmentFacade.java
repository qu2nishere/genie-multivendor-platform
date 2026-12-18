// Cửa công khai của shipping cho order (C4) và support (C8) — plan C4 N2, H04.04, H05.01; C8 D7
package com.genie.shipping.shipment.application;

import com.genie.shipping.carrier.application.CarrierGateway.Parcel;
import com.genie.shipping.carrier.application.CarrierGateway.Quote;
import com.genie.shipping.carrier.application.CarrierGateway.Waybill;
import com.genie.shipping.carrier.application.CarrierRouter;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gọi hãng ({@link #quotes}, {@link #create}) <b>không</b> mở transaction — người gọi gọi ngoài transaction CSDL dài (N4),
 * sau đó ghi vận đơn bằng {@link #recordOutbound} trong transaction đổi trạng thái đơn. Module khác không ghi thẳng bảng
 * {@code shipment_trackings}.
 */
@Component
@RequiredArgsConstructor
public class ShipmentFacade {

    private final CarrierRouter router;
    private final JdbcTemplate jdbc;

    public List<Quote> quotes(Parcel parcel) {
        return router.quotes(parcel);
    }

    /**
     * Tạo vận đơn chiều đi ở hãng (chưa ghi CSDL). {@code carrier = null} → hãng đề xuất. Giao lại hàng đã hoàn về (plan
     * 2026-12-18): mã gửi hãng thêm hậu tố {@code -G<lần giao>} nên không trùng vận đơn cũ.
     */
    public Waybill create(Parcel parcel, String carrier) {
        return router.create(outboundAttempt(parcel), carrier);
    }

    /** Đơn đã từng có vận đơn chiều đi bị hoàn về (lần bàn giao này là giao lại — phí shop chịu). */
    public boolean hasReturnedOutbound(long orderId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM shipment_trackings WHERE order_id = ? "
                + "AND direction = 'OUTBOUND' AND status = 'RETURNED')", Boolean.class, orderId));
    }

    /**
     * Tạo vận đơn chiều đi theo đúng hãng khách hàng đã chọn khi thanh toán (không xét cấu hình shop hiện tại phòng
     * trường hợp shop tắt hãng sau khi khách đã đặt đơn). Giao lại hàng hoàn về vẫn gắn hậu tố {@code -G<lần giao>}.
     */
    public Waybill createForBuyerCarrier(Parcel parcel, String carrier) {
        return router.createWith(carrier, outboundAttempt(parcel));
    }

    private Parcel outboundAttempt(Parcel parcel) {
        Integer previous = jdbc.queryForObject("SELECT count(*) FROM shipment_trackings WHERE order_id = ? "
                + "AND direction = 'OUTBOUND'", Integer.class, parcel.orderId());
        return previous == null || previous == 0 ? parcel : parcel.withCode(parcel.code() + "-G" + (previous + 1));
    }

    /** Ghi vận đơn chiều đi vừa tạo — {@code AWAITING_PICKUP}; trùng mã ({@code uk_shipment_carrier_tracking}) → lỗi. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordOutbound(long orderId, Waybill bill) {
        jdbc.update("""
                INSERT INTO shipment_trackings (order_id, direction, tracking_code, carrier_type, carrier_order_id,
                                                status, shipping_fee_actual)
                VALUES (?, 'OUTBOUND', ?, ?, ?, 'AWAITING_PICKUP', ?)
                """, orderId, bill.trackingCode(), bill.carrier(), bill.trackingCode(), bill.fee());
    }

    /** Vận đơn chiều đi mới nhất của đơn (nếu có). */
    public Optional<Waybill> outbound(long orderId) {
        return jdbc.query("""
                SELECT carrier_type, tracking_code, shipping_fee_actual FROM shipment_trackings
                WHERE order_id = ? AND direction = 'OUTBOUND' ORDER BY id DESC LIMIT 1
                """, (rs, n) -> new Waybill(rs.getString(1), rs.getString(2), rs.getLong(3)), orderId)
                .stream().findFirst();
    }

    /**
     * Vận đơn chiều về cho một yêu cầu trả hàng (C8 D7): C8 dựng {@link Parcel} với người gửi là khách, người nhận là kho
     * shop, {@code cod = 0}; dùng đúng hãng của đơn gốc (không xét hãng shop đang bật). Mã gửi hãng thêm hậu tố
     * {@code -R<refundRequestId>} nên không trùng vận đơn chiều đi. Gọi lại cho cùng yêu cầu → trả vận đơn cũ.
     */
    @Transactional
    public Waybill createReturn(long refundRequestId, Parcel parcel, String carrier) {
        Optional<Waybill> existing = jdbc.query("""
                SELECT carrier_type, tracking_code, shipping_fee_actual FROM shipment_trackings
                WHERE refund_request_id = ? AND order_id = ? AND direction = 'RETURN'
                """, (rs, n) -> new Waybill(rs.getString(1), rs.getString(2), rs.getLong(3)),
                refundRequestId, parcel.orderId()).stream().findFirst();
        if (existing.isPresent()) {
            return existing.get();
        }
        Waybill bill = router.createWith(carrier, parcel.withCode(parcel.code() + "-R" + refundRequestId));
        jdbc.update("""
                INSERT INTO shipment_trackings (order_id, refund_request_id, direction, carrier_type, tracking_code,
                                                carrier_order_id, status, shipping_fee_actual)
                VALUES (?, ?, 'RETURN', ?, ?, ?, 'AWAITING_PICKUP', ?)
                """, parcel.orderId(), refundRequestId, bill.carrier(), bill.trackingCode(), bill.trackingCode(),
                bill.fee());
        return bill;
    }
}
