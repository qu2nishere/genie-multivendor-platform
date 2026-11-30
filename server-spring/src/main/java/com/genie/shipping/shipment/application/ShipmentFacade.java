package com.genie.shipping.shipment.application;

import com.genie.shipping.carrier.application.CarrierGateway.*;
import com.genie.shipping.carrier.application.CarrierRouter;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ShipmentFacade {
    private final CarrierRouter router;
    private final JdbcTemplate jdbc;

    public List<Quote> quotes(Parcel parcel) { return router.quotes(parcel); }

    public Waybill create(Parcel parcel,String carrier) { return router.create(parcel,carrier); }

    /** C8 supplies the reverse pickup and destination, plus a stable client code for this refund. */
    public Waybill createReturn(long refundRequestId,Parcel parcel,String carrier) {
        var existing=jdbc.query("""
                select carrier_type,tracking_code,shipping_fee_actual from shipment_trackings
                where refund_request_id=? and order_id=? and direction='RETURN'
                """,(rs,n)->new Waybill(rs.getString(1),rs.getString(2),rs.getLong(3)),refundRequestId,parcel.orderId());
        if (!existing.isEmpty()) return existing.getFirst();
        var bill=create(parcel,carrier);
        jdbc.update("""
                insert into shipment_trackings(order_id,refund_request_id,direction,carrier_type,
                    tracking_code,carrier_order_id,status,shipping_fee_actual)
                values (?,?,'RETURN',?,?,?,'AWAITING_PICKUP',?)
                """,parcel.orderId(),refundRequestId,bill.carrier(),bill.trackingCode(),bill.trackingCode(),bill.fee());
        return bill;
    }
}
