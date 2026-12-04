// Nhận hành trình từ hãng (UC-LOG-03; plan C4 D11, N5, H06.02) — dùng chung cho webhook và ShipmentSyncJob (D14)
package com.genie.shipping.shipment.application;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.shipping.shipment.domain.CarrierType;
import com.genie.shipping.shipment.domain.ShipmentEvent;
import com.genie.shipping.shipment.domain.ShipmentEventRepository;
import com.genie.shipping.shipment.domain.ShipmentTracking;
import com.genie.shipping.shipment.domain.ShipmentTrackingRepository;
import com.genie.shipping.shipment.domain.ShipmentTrackingStatus;
import com.genie.shipping.shipment.event.ShipmentStatusChangedEvent;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Xác thực {@code secret} trên URL theo hãng ({@code <HÃNG>_WEBHOOK_SECRET}, so sánh hằng thời gian); khóa dòng vận đơn rồi
 * ghi {@link ShipmentEvent} (trùng {@code carrier_event_id} → bỏ qua); trạng thái chỉ <b>tiến</b> — sự kiện cũ tới muộn chỉ
 * lưu lịch sử. Trạng thái tiến → phát {@link ShipmentStatusChangedEvent} đồng bộ (order / support đổi theo, cùng transaction).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CarrierWebhookService {

    private final ShipmentTrackingRepository shipments;
    private final ShipmentEventRepository history;
    private final ApplicationEventPublisher events;
    private final Environment env;
    private final Clock clock;

    /** Hãng lạ → {@code 404}; sai / chưa cấu hình secret → {@code 401}. */
    public CarrierType authenticate(String carrier, String supplied) {
        CarrierType type;
        try {
            type = CarrierType.valueOf(carrier.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        String secret = env.getProperty(type.name() + "_WEBHOOK_SECRET", "");
        if (secret.isBlank() || !MessageDigest.isEqual(secret.getBytes(StandardCharsets.UTF_8),
                supplied.getBytes(StandardCharsets.UTF_8))) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return type;
    }

    /** Ghi nhận một trạng thái thô; vận đơn lạ → log WARN và bỏ qua (hãng vẫn nhận 200 — D11). */
    @Transactional
    public void apply(CarrierType carrier, String tracking, String raw, OffsetDateTime at, String location,
                      String reason) {
        ShipmentTracking shipment = shipments.findByCarrierTypeAndTrackingCode(carrier, tracking).orElse(null);
        if (shipment == null) {
            log.warn("Không có vận đơn {} {} — bỏ qua sự kiện {}", carrier, tracking, raw);
            return;
        }
        String key = tracking + "|" + raw + "|" + at.toInstant();
        if (history.existsByShipmentIdAndCarrierEventId(shipment.getId(), key)) {
            return;   // hãng gửi lại
        }
        boolean stale = history.findFirstByShipmentIdOrderByOccurredAtDescIdDesc(shipment.getId())
                .map(latest -> at.isBefore(latest.getOccurredAt())).orElse(false);
        history.save(ShipmentEvent.builder().shipmentId(shipment.getId()).carrierEventId(key).eventStatus(raw)
                .occurredAt(at).receivedAt(OffsetDateTime.now(clock)).location(location).description(reason).build());
        ShipmentTrackingStatus status = CarrierStatusMapper.map(raw);
        if (status == null) {
            log.warn("Trạng thái {} của {} chưa có trong bảng chuẩn hóa (vận đơn {})", raw, carrier, tracking);
        }
        if (stale || !CarrierStatusMapper.advances(shipment.getStatus(), status)) {
            return;
        }
        shipment.applyCarrierStatus(status, at);
        events.publishEvent(new ShipmentStatusChangedEvent(shipment.getId(), shipment.getOrderId(),
                shipment.getDirection().name(), shipment.getRefundRequestId(), tracking, status.name(), at));
    }
}
