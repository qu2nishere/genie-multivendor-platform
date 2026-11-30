package com.genie.shipping.carrier.application;

import com.genie.shipping.fee.application.FlatFeeTable;
import org.springframework.stereotype.Component;

@Component
public class StubCarrierGateway implements CarrierGateway {
    public Quote quote(String carrier, Parcel p) {
        long base = FlatFeeTable.fee(p.origin(), p.destination());
        return switch (carrier) {
            case "GHN" -> new Quote(carrier,base,2,false);
            case "GHTK" -> new Quote(carrier,base-2000,3,false);
            case "VIETTEL_POST" -> new Quote(carrier,base+1000,3,false);
            case "JNT_EXPRESS" -> new Quote(carrier,base+2000,4,false);
            case "GENIE_EXPRESS" -> {
                if (!localDeliveryAvailable(p)) throw new IllegalArgumentException("Outside local delivery area");
                yield new Quote(carrier, base, 1, false);
            }
            default -> throw new IllegalArgumentException("Carrier unavailable for route");
        };
    }

    private static boolean localDeliveryAvailable(Parcel parcel) {
        if (parcel.weight() <= 0 || parcel.weight() > 30_000 || parcel.origin() == null
                || parcel.origin() != parcel.destination() || parcel.address() == null) return false;
        var address = parcel.address();
        double fromLat = address.path("pickup_lat").asDouble(Double.NaN);
        double fromLng = address.path("pickup_lng").asDouble(Double.NaN);
        double toLat = address.path("lat").asDouble(Double.NaN);
        double toLng = address.path("lng").asDouble(Double.NaN);
        if (Math.abs(fromLat) > 90 || Math.abs(toLat) > 90
                || Math.abs(fromLng) > 180 || Math.abs(toLng) > 180) return false;
        double latTerm = Math.sin(Math.toRadians(toLat - fromLat) / 2);
        double lngTerm = Math.sin(Math.toRadians(toLng - fromLng) / 2);
        double haversine = latTerm * latTerm + Math.cos(Math.toRadians(fromLat))
                * Math.cos(Math.toRadians(toLat)) * lngTerm * lngTerm;
        return 2 * 6371 * Math.asin(Math.sqrt(haversine)) <= 15;
    }

    public Waybill create(String carrier, Parcel p) {
        return new Waybill(carrier, carrier + "-" + p.code(), quote(carrier,p).fee());
    }
}
