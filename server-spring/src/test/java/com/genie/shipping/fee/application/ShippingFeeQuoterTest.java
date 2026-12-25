package com.genie.shipping.fee.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.common.cache.JsonCache;
import com.genie.shipping.shipment.domain.VendorShippingConfig;
import com.genie.shipping.shipment.domain.VendorShippingConfigRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

/** UC-ORD-06 — freeship, thiếu kho, chế độ stub / http, GHN lỗi, tuyến không hỗ trợ, cache (plan C2 O05.06). */
class ShippingFeeQuoterTest {

    private final VendorShippingConfigRepository configs = mock(VendorShippingConfigRepository.class);
    private final GhnFeeClient ghn = mock(GhnFeeClient.class);
    private final GhtkFeeClient ghtk = mock(GhtkFeeClient.class);
    private final Map<String, String> redisData = new HashMap<>();
    private JsonCache cache;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> ops = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);
        when(ops.get(anyString())).thenAnswer(i -> redisData.get(i.<String>getArgument(0)));
        org.mockito.Mockito.doAnswer(i -> redisData.put(i.getArgument(0), i.getArgument(1)))
                .when(ops).set(anyString(), anyString(), any(Duration.class));
        cache = new JsonCache(redis, new ObjectMapper());
        when(configs.findByVendorId(anyLong())).thenReturn(Optional.empty());
    }

    @SuppressWarnings("unchecked")
    private ShippingFeeQuoter quoter(GhnFeeClient client) {
        return quoter(client, null);
    }

    @SuppressWarnings("unchecked")
    private ShippingFeeQuoter quoter(GhnFeeClient ghnClient, GhtkFeeClient ghtkClient) {
        ObjectProvider<GhnFeeClient> ghnProvider = mock(ObjectProvider.class);
        when(ghnProvider.getIfAvailable()).thenReturn(ghnClient);
        ObjectProvider<GhtkFeeClient> ghtkProvider = mock(ObjectProvider.class);
        when(ghtkProvider.getIfAvailable()).thenReturn(ghtkClient);
        return new ShippingFeeQuoter(configs, ghnProvider, ghtkProvider, cache);
    }

    /** Kho ở tỉnh 79 có shop GHN {@code 99}; giao tới tỉnh {@code to}, phường {@code ward} (mã v3; NULL = thiếu). */
    private static Parcel parcel(int to, String ward, long subtotal, boolean sellerPays) {
        return parcel(to, ward, subtotal, sellerPays, 99);
    }

    private static Parcel parcel(int to, String ward, long subtotal, boolean sellerPays, Integer ghnShopId) {
        return new Parcel(5L, 79, ghnShopId, to, ward, "Người nhận", "0901234567", "25 Nguyễn Huệ, Phường A, Tỉnh B",
                800, 20, 10, 5, subtotal, sellerPays);
    }

    @Test
    void stubModeUsesFlatTableAsExactFee() {
        ShippingQuote same = quoter(null).quote(parcel(79, null, 100_000, false));
        assertThat(same.customerFee()).isEqualTo(15_000);
        assertThat(same.estimated()).isFalse();
        assertThat(quoter(null).quote(parcel(1, null, 100_000, false)).customerFee()).isEqualTo(30_000);
    }

    @Test
    void shopWithoutPickupGetsEstimatedInterProvinceFee() {
        Parcel noPickup = new Parcel(5L, null, null, 79, "1003506", "A", "0901", "addr", 500, null, null, null, 10_000,
                false);
        ShippingQuote q = quoter(ghn).quote(noPickup);
        assertThat(q.customerFee()).isEqualTo(30_000);
        assertThat(q.estimated()).isTrue();
        verify(ghn, never()).fee(any());
    }

    @Test
    void freeshipThresholdOrSellerPaysMakesCustomerFeeZero() {
        when(configs.findByVendorId(5L)).thenReturn(Optional.of(
                VendorShippingConfig.builder().vendorId(5L).freeshipThreshold(new BigDecimal("299000")).build()));
        ShippingQuote reached = quoter(null).quote(parcel(1, null, 299_000, false));
        assertThat(reached.freeByShop()).isTrue();
        assertThat(reached.freeShipThreshold()).isEqualTo(299_000);
        assertThat(reached.customerFee()).isZero();
        assertThat(reached.carrierFee()).isEqualTo(30_000);
        ShippingQuote missing = quoter(null).quote(parcel(1, null, 298_999, false));
        assertThat(missing.freeByShop()).isFalse();
        assertThat(missing.customerFee()).isEqualTo(30_000);
        assertThat(quoter(null).quote(parcel(1, null, 1_000, true)).customerFee()).isZero();
    }

    @Test
    void shopFreeshipCoversEveryCarrierTheBuyerCanPick() {
        when(configs.findByVendorId(5L)).thenReturn(Optional.of(VendorShippingConfig.builder().vendorId(5L)
                .jtEnabled(true).freeshipThreshold(new BigDecimal("299000")).build()));
        ShippingQuote q = quoter(null).quote(parcel(1, null, 300_000, false), "JNT_EXPRESS");
        assertThat(q.selectedCarrier()).isEqualTo("JNT_EXPRESS");
        assertThat(q.carrierFee()).isEqualTo(32_000);
        assertThat(q.customerFee()).isZero();
        assertThat(q.carriers()).hasSizeGreaterThan(1).allMatch(c -> c.customerFee() == 0);
    }

    @Test
    void zeroThresholdMeansEveryOrderShipsFree() {
        when(configs.findByVendorId(5L)).thenReturn(Optional.of(
                VendorShippingConfig.builder().vendorId(5L).freeshipThreshold(BigDecimal.ZERO).build()));
        assertThat(quoter(null).quote(parcel(1, null, 1_000, false)).freeByShop()).isTrue();
    }

    @Test
    void httpModeWithoutGhnShopOrWardFallsBackToEstimatedFee() {
        ShippingQuote noShop = quoter(ghn).quote(parcel(1, "1003476", 100_000, false, null));
        assertThat(noShop.estimated()).isTrue();
        assertThat(noShop.customerFee()).isEqualTo(30_000);
        assertThat(quoter(ghn).quote(parcel(1, null, 100_000, false)).estimated()).isTrue();
        verify(ghn, never()).fee(any());
    }

    @Test
    void twoLevelAddressIsQuotedByGhnWithoutDistrict() {
        when(ghn.fee(any())).thenReturn(53_900L);
        ShippingQuote q = quoter(ghn).quote(parcel(1000000, "1003476", 100_000, false));
        assertThat(q.customerFee()).isEqualTo(53_900);
        assertThat(q.estimated()).isFalse();
    }

    @Test
    void httpModeAsksGhnOnceThenServesFromCache() {
        when(ghn.fee(any())).thenReturn(27_500L);
        ShippingQuote first = quoter(ghn).quote(parcel(1, "1003476", 100_000, false));
        ShippingQuote second = quoter(ghn).quote(parcel(1, "1003476", 100_000, false));
        assertThat(first.customerFee()).isEqualTo(27_500);
        assertThat(first.estimated()).isFalse();
        assertThat(second.customerFee()).isEqualTo(27_500);
        verify(ghn, times(1)).fee(any());
    }

    @Test
    void ghnErrorFallsBackAndUnsupportedRouteIsUnavailable() {
        when(ghn.fee(any())).thenThrow(new IllegalStateException("timeout"));
        ShippingQuote err = quoter(ghn).quote(parcel(79, "1003506", 100_000, false));
        assertThat(err.estimated()).isTrue();
        assertThat(err.customerFee()).isEqualTo(15_000);

        GhnFeeClient noRoute = mock(GhnFeeClient.class);
        when(noRoute.fee(any())).thenThrow(new GhnFeeClient.RouteNotSupportedException("route"));
        assertThat(quoter(noRoute).quote(parcel(1, "1003477", 100_000, false)).unavailable()).isTrue();
    }

    @Test
    void mixedParcelChargesCustomerOnlyForBuyerPortionAndKeepsFullCarrierFee() {
        when(ghn.fee(any())).thenAnswer(inv -> {
            Parcel p = inv.getArgument(0);
            return p.weightGrams() > 1000 ? 33_590L : 22_001L;
        });
        Parcel mixed = new Parcel(5L, 79, 99, 1, "1003476", "Người nhận", "0901234567", "25 Nguyễn Huệ",
                2350, null, null, null, 2_538_000, false,
                new Parcel.BuyerPortion(500, null, null, null, 279_000));
        ShippingQuote q = quoter(ghn).quote(mixed);
        assertThat(q.carrierFee()).isEqualTo(33_590);
        assertThat(q.customerFee()).isEqualTo(22_001);
        assertThat(q.freeByShop()).isFalse();
        assertThat(q.estimated()).isFalse();
    }

    @Test
    void returnsAllEnabledCarriersAndAppliesRequestedBuyerCarrier() {
        when(configs.findByVendorId(5L)).thenReturn(Optional.of(
                VendorShippingConfig.builder()
                        .vendorId(5L)
                        .ghnEnabled(true)
                        .ghtkEnabled(true)
                        .vtpEnabled(true)
                        .jtEnabled(false)
                        .build()));
        ShippingQuote defaultQuote = quoter(null).quote(parcel(1, null, 100_000, false), null);
        assertThat(defaultQuote.selectedCarrier()).isEqualTo("GHN");
        assertThat(defaultQuote.customerFee()).isEqualTo(30_000);
        assertThat(defaultQuote.carriers()).extracting(ShippingQuote.CarrierOption::carrier)
                .containsExactly("GHTK", "GHN", "VIETTEL_POST");

        ShippingQuote ghtk = quoter(null).quote(parcel(1, null, 100_000, false), "GHTK");
        assertThat(ghtk.selectedCarrier()).isEqualTo("GHTK");
        assertThat(ghtk.customerFee()).isEqualTo(28_000);
        assertThat(ghtk.carriers().stream().filter(ShippingQuote.CarrierOption::selected).findFirst())
                .isPresent()
                .get()
                .extracting(ShippingQuote.CarrierOption::carrier)
                .isEqualTo("GHTK");

        ShippingQuote vtp = quoter(null).quote(parcel(1, null, 100_000, false), "VIETTEL_POST");
        assertThat(vtp.selectedCarrier()).isEqualTo("VIETTEL_POST");
        assertThat(vtp.customerFee()).isEqualTo(31_000);
    }

    @Test
    void ghtkHttpModeQuotesCachesAndFallsBackOnError() {
        when(ghtk.fee(any())).thenReturn(23_100L);
        Parcel withNames = new Parcel(5L, 202, 6849866, 1000001, "1003580", "ĐĂNG QUÂN", "0374389294",
                "8 Khổng Tử, Phường Thủ Đức, Hồ Chí Minh", 500, null, null, null, 75_000, false, null,
                "TP. Hồ Chí Minh", "Quận 1", "P. Bến Nghé", "Hồ Chí Minh", "Phường Thủ Đức");
        ShippingQuote first = quoter(null, ghtk).quote(withNames, "GHTK");
        ShippingQuote second = quoter(null, ghtk).quote(withNames, "GHTK");
        assertThat(first.selectedCarrier()).isEqualTo("GHTK");
        assertThat(first.customerFee()).isEqualTo(23_100);
        assertThat(first.estimated()).isFalse();
        assertThat(second.customerFee()).isEqualTo(23_100);
        verify(ghtk, times(1)).fee(any());

        // Thiếu tên tỉnh → fallback bảng dự phòng + estimated = true
        ShippingQuote missingProvince = quoter(null, ghtk).quote(parcel(1, "1003476", 100_000, false), "GHTK");
        assertThat(missingProvince.customerFee()).isEqualTo(28_000);
        assertThat(missingProvince.estimated()).isTrue();

        // GHTK lỗi mạng → fallback bảng dự phòng + estimated = true
        GhtkFeeClient broken = mock(GhtkFeeClient.class);
        when(broken.fee(any())).thenThrow(new IllegalStateException("timeout"));
        redisData.clear();
        ShippingQuote fallback = quoter(null, broken).quote(withNames, "GHTK");
        assertThat(fallback.customerFee()).isEqualTo(28_000);
        assertThat(fallback.estimated()).isTrue();
    }

    @Test
    void flatTable() {
        assertThat(FlatFeeTable.fee(79, 79)).isEqualTo(15_000);
        assertThat(FlatFeeTable.fee(79, 1)).isEqualTo(30_000);
        assertThat(FlatFeeTable.fee(null, 1)).isEqualTo(30_000);
    }
}
