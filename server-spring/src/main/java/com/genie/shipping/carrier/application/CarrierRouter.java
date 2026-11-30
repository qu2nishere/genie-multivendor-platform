package com.genie.shipping.carrier.application;

import com.genie.common.error.*;
import com.genie.shipping.shipment.domain.*;
import java.util.*;
import java.util.concurrent.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CarrierRouter {
    private final StubCarrierGateway stub;
    private final Optional<GhnCarrierGateway> ghn;
    private final VendorShippingConfigRepository configs;

    private CarrierGateway gateway(String carrier) {
        return carrier.equals("GHN") && ghn.isPresent() ? ghn.get() : stub;
    }

    public List<CarrierGateway.Quote> quotes(CarrierGateway.Parcel p) {
        var config = configs.findByVendorId(p.vendorId()).orElseGet(() -> VendorShippingConfig.builder().build());
        var enabled = Arrays.stream(CarrierType.values()).filter(config::supports).toList();
        var futures = enabled.stream().map(c -> CompletableFuture.supplyAsync(() -> gateway(c.name()).quote(c.name(),p))
                .completeOnTimeout(null,3,TimeUnit.SECONDS).exceptionally(e -> null)).toList();
        var quotes = futures.stream().map(CompletableFuture::join).filter(Objects::nonNull).toList();
        if (quotes.isEmpty()) {
            if (!enabled.contains(CarrierType.GHN)) throw new BusinessException(ErrorCode.NO_CARRIER);
            return List.of(new CarrierGateway.Quote("GHN",p.checkoutFee(),2,true));
        }
        int fastest = quotes.stream().mapToInt(CarrierGateway.Quote::estimatedDays).min().orElseThrow();
        var best = quotes.stream().filter(q -> q.estimatedDays() <= fastest+1)
                .min(Comparator.comparingLong(CarrierGateway.Quote::fee)).orElseThrow();
        return quotes.stream().map(q -> new CarrierGateway.Quote(q.carrier(),q.fee(),q.estimatedDays(),q==best)).toList();
    }

    public CarrierGateway.Waybill create(CarrierGateway.Parcel parcel,String requested) {
        var quote = quotes(parcel).stream().filter(q -> requested == null ? q.isSelected() : requested.equals(q.carrier()))
                .findFirst().orElseThrow(() -> new BusinessException(ErrorCode.NO_CARRIER));
        try { return gateway(quote.carrier()).create(quote.carrier(),parcel); }
        catch (RuntimeException ex) { throw new BusinessException(ErrorCode.CARRIER_FAILED); }
    }
}
