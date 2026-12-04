// Đồng bộ khi lỡ webhook (plan C4 D14, H06.05; API 12.2 — 30 phút) — chỉ chạy khi genie.shipping.carrier-mode=http
package com.genie.shipping.shipment.application;

import com.genie.shipping.carrier.application.CarrierRouter;
import com.genie.shipping.shipment.domain.CarrierType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Vận đơn GHN chưa ở trạng thái cuối và không có sự kiện quá 6 giờ → hỏi GHN chi tiết rồi đi cùng đường webhook
 * ({@link CarrierWebhookService#apply} — cùng chống trùng, cùng luật chỉ tiến). Mỗi vận đơn một transaction; lỗi một vận đơn
 * không chặn vận đơn khác.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "genie.shipping.carrier-mode", havingValue = "http")
public class ShipmentSyncJob {

    private final JdbcTemplate jdbc;
    private final CarrierRouter carriers;
    private final CarrierWebhookService updates;

    private record Pending(String code, int shopId) {
    }

    @Scheduled(fixedDelayString = "${genie.shipping.sync-interval:PT30M}")
    public void sync() {
        var rows = jdbc.query("""
                SELECT s.tracking_code, v.ghn_shop_id
                FROM shipment_trackings s
                JOIN orders o ON o.id = s.order_id
                JOIN vendor_profiles v ON v.user_id = o.vendor_id
                WHERE s.carrier_type = 'GHN' AND v.ghn_shop_id IS NOT NULL AND s.tracking_code IS NOT NULL
                  AND s.status NOT IN ('DELIVERED', 'RETURNED', 'LOST')
                  AND coalesce((SELECT max(e.received_at) FROM shipment_events e WHERE e.shipment_id = s.id),
                               o.ready_for_pickup_at, o.created_at) < now() - interval '6 hours'
                ORDER BY s.id
                """, (rs, n) -> new Pending(rs.getString(1), rs.getInt(2)));
        for (Pending row : rows) {
            try {
                carriers.detail(CarrierType.GHN.name(), row.code(), row.shopId()).ifPresent(latest ->
                        updates.apply(CarrierType.GHN, row.code(), latest.status(), latest.at(), null, null));
            } catch (RuntimeException e) {
                log.warn("Không đồng bộ được vận đơn GHN {}: {}", row.code(), e.toString());
            }
        }
    }
}
