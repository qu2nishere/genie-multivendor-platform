package com.genie.shipping.carrier.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.shipping.carrier.application.CarrierGateway.Parcel;
import com.genie.shipping.carrier.application.CarrierGateway.Quote;
import com.genie.shipping.shipment.domain.VendorShippingConfig;
import com.genie.shipping.shipment.domain.VendorShippingConfigRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/** Điều phối hãng (plan C4 D6, H04.05; plan sửa C4 S05.04). */
class CarrierRouterTest {

    private static final Parcel P = new Parcel(1, 7, "TR-1", null, 79, 79, null, 500, 20, 15, 10, 0, 30_000,
            0, List.of(), null, null);

    /** Hãng giả: phản hồi theo bảng {@code carrier → hàm}. */
    private static CarrierGateway fake(Map<String, Function<String, Quote>> quotes) {
        return new CarrierGateway() {
            @Override
            public boolean serves(String carrier) {
                return true;
            }

            @Override
            public Quote quote(String carrier, Parcel parcel) {
                return quotes.get(carrier).apply(carrier);
            }

            @Override
            public Waybill create(String carrier, Parcel parcel) {
                if (carrier.equals("VIETTEL_POST")) {
                    throw new IllegalStateException("down");
                }
                return new Waybill(carrier, carrier + "-1", 1);
            }
        };
    }

    private CarrierRouter router(CarrierGateway gateway, VendorShippingConfig config) {
        VendorShippingConfigRepository repo = mock(VendorShippingConfigRepository.class);
        when(repo.findByVendorId(7L)).thenReturn(Optional.of(config));
        return new CarrierRouter(List.of(gateway), repo);
    }

    private static VendorShippingConfig all() {
        return VendorShippingConfig.builder().vendorId(7L).ghnEnabled(true).ghtkEnabled(true).vtpEnabled(true)
                .jtEnabled(true).genieExpressEnabled(false).build();
    }

    @Test
    void slowCarrierIsDroppedAndCheapestWithinOneDayOfFastestIsRecommended() {
        var gateway = fake(Map.of(
                "GHN", c -> new Quote(c, 30_000, 2, false),
                "GHTK", c -> new Quote(c, 25_000, 3, false),          // chậm hơn 1 ngày nhưng rẻ hơn → đề xuất
                "VIETTEL_POST", c -> {
                    sleep(4_000);                                      // quá 3 giây → bị bỏ
                    return new Quote(c, 1_000, 2, false);
                },
                "JNT_EXPRESS", c -> new Quote(c, 10_000, 5, false)));  // rẻ nhất nhưng chậm quá → không đề xuất
        var quotes = router(gateway, all()).quotes(P);
        assertThat(quotes).extracting(Quote::carrier).containsExactlyInAnyOrder("GHN", "GHTK", "JNT_EXPRESS");
        assertThat(quotes).filteredOn(Quote::isSelected).extracting(Quote::carrier).containsExactly("GHTK");
    }

    @Test
    void everyCarrierFailingFallsBackToGhnAtCheckoutFee() {
        Function<String, Quote> boom = c -> {
            throw new IllegalStateException("down");
        };
        var gateway = fake(Map.of("GHN", boom, "GHTK", boom, "VIETTEL_POST", boom, "JNT_EXPRESS", boom));
        assertThat(router(gateway, all()).quotes(P)).containsExactly(new Quote("GHN", 30_000, 2, true));
    }

    @Test
    void noEnabledCarrierWithoutGhnIsConflict() {
        Function<String, Quote> boom = c -> {
            throw new IllegalStateException("down");
        };
        var config = VendorShippingConfig.builder().vendorId(7L).ghnEnabled(false).ghtkEnabled(true).build();
        assertThatThrownBy(() -> router(fake(Map.of("GHTK", boom)), config).quotes(P))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.NO_CARRIER);
    }

    @Test
    void requestedCarrierMustBeEnabledAndItsFailureIsBadGateway() {
        var config = VendorShippingConfig.builder().vendorId(7L).ghnEnabled(true).ghtkEnabled(false)
                .vtpEnabled(true).build();
        var router = router(fake(Map.of()), config);
        assertThat(router.create(P, "GHN").trackingCode()).isEqualTo("GHN-1");
        assertThatThrownBy(() -> router.create(P, "GHTK"))
                .extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.NO_CARRIER);
        assertThatThrownBy(() -> router.create(P, "VIETTEL_POST"))
                .extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.CARRIER_FAILED);
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
