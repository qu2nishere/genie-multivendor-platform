// Hãng vận chuyển giả lập (plan C4 D5) — GHTK / VIETTEL_POST / JNT_EXPRESS / GENIE_EXPRESS luôn dùng bản này; GHN khi chế độ stub
package com.genie.shipping.carrier.infra;

import com.genie.shipping.carrier.application.CarrierGateway;
import com.genie.shipping.fee.application.FlatFeeTable;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Phí = bảng phí vùng ({@link FlatFeeTable}) ± chênh lệch cố định theo hãng; ETA cố định. Mã vận đơn {@code <hãng>-<mã gửi>}
 * — cùng mã gửi luôn ra cùng vận đơn nên gọi lại không tạo thêm. Xếp cuối để adapter thật (GHN) được chọn trước.
 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
public class StubCarrierGateway implements CarrierGateway {

    /** Genie Express: nội thành ≤ 15 km, ≤ 30 kg (D5). */
    static final double LOCAL_MAX_KM = 15;
    static final int LOCAL_MAX_GRAMS = 30_000;
    private static final double EARTH_RADIUS_KM = 6371;

    @Override
    public boolean serves(String carrier) {
        return true;
    }

    @Override
    public Quote quote(String carrier, Parcel p) {
        long base = FlatFeeTable.fee(p.origin(), p.destination());
        return switch (carrier) {
            case "GHN" -> new Quote(carrier, base, 2, false);
            case "GHTK" -> new Quote(carrier, base - 2000, 3, false);
            case "VIETTEL_POST" -> new Quote(carrier, base + 1000, 3, false);
            case "JNT_EXPRESS" -> new Quote(carrier, base + 2000, 4, false);
            case "GENIE_EXPRESS" -> {
                if (!localDeliveryAvailable(p)) {
                    throw new IllegalArgumentException("Ngoài vùng giao nội thành Genie Express");
                }
                yield new Quote(carrier, base, 1, false);
            }
            default -> throw new IllegalArgumentException("Hãng không phục vụ tuyến này: " + carrier);
        };
    }

    @Override
    public Waybill create(String carrier, Parcel p) {
        return new Waybill(carrier, carrier + "-" + p.code(), quote(carrier, p).fee());
    }

    /** Thiếu tọa độ một trong hai đầu → bỏ qua Genie Express (D5). */
    static boolean localDeliveryAvailable(Parcel p) {
        if (p.weight() <= 0 || p.weight() > LOCAL_MAX_GRAMS || p.origin() == null || p.origin() != p.destination()
                || p.from() == null || p.to() == null) {
            return false;
        }
        return distanceKm(p.from(), p.to()) <= LOCAL_MAX_KM;
    }

    /** Khoảng cách Haversine (km). */
    static double distanceKm(Coordinates a, Coordinates b) {
        double latTerm = Math.sin(Math.toRadians(b.lat() - a.lat()) / 2);
        double lngTerm = Math.sin(Math.toRadians(b.lng() - a.lng()) / 2);
        double h = latTerm * latTerm
                + Math.cos(Math.toRadians(a.lat())) * Math.cos(Math.toRadians(b.lat())) * lngTerm * lngTerm;
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(h));
    }
}
