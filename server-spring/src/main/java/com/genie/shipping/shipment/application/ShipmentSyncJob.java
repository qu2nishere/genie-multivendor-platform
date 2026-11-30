package com.genie.shipping.shipment.application;

import com.genie.shipping.carrier.application.GhnCarrierGateway;
import com.genie.shipping.shipment.domain.CarrierType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(name="CARRIER_MODE",havingValue="http")
public class ShipmentSyncJob {
    private final JdbcTemplate jdbc;
    private final GhnCarrierGateway ghn;
    private final CarrierWebhookService updates;
    private record Pending(String code,int shop) {}

    @Scheduled(fixedDelayString="PT30M")
    public void sync() {
        var rows=jdbc.query("""
                select s.tracking_code,v.ghn_shop_id from shipment_trackings s
                join orders o on o.id=s.order_id join vendor_profiles v on v.user_id=o.vendor_id
                where s.carrier_type='GHN' and v.ghn_shop_id is not null and s.tracking_code is not null
                and s.status not in ('DELIVERED','RETURNED','LOST') and
                coalesce((select max(e.received_at) from shipment_events e where e.shipment_id=s.id),
                         o.ready_for_pickup_at,o.created_at) < now() - interval '6 hours'
                order by s.id
                """,(rs,n)->new Pending(rs.getString(1),rs.getInt(2)));
        for (var row:rows) {
            try {
                var latest=ghn.detail(row.code,row.shop);
                updates.apply(CarrierType.GHN,row.code,latest.status(),latest.at(),null,null);
            } catch (RuntimeException e) { log.warn("Cannot sync GHN waybill {}",row.code); }
        }
    }
}
