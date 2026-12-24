// Điều phối đa hãng (UC-LOG-15; plan C4 D6, H04.03; plan sửa C4 S02.02)
package com.genie.shipping.carrier.application;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.shipping.carrier.application.CarrierGateway.Parcel;
import com.genie.shipping.carrier.application.CarrierGateway.Quote;
import com.genie.shipping.carrier.application.CarrierGateway.Tracking;
import com.genie.shipping.carrier.application.CarrierGateway.Waybill;
import com.genie.shipping.shipment.domain.CarrierType;
import com.genie.shipping.shipment.domain.VendorShippingConfig;
import com.genie.shipping.shipment.domain.VendorShippingConfigRepository;
import jakarta.annotation.PreDestroy;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Báo giá song song các hãng shop bật (mỗi hãng tối đa 3 giây, lỗi / quá hạn → bỏ hãng đó và log WARN); đề xuất hãng phí
 * thấp nhất trong các hãng có ETA ≤ ETA nhanh nhất + 1 ngày; mọi hãng lỗi mà shop bật GHN → GHN với phí khách đã trả.
 * Gọi hãng chạy trên luồng riêng (không dùng {@code ForkJoinPool.commonPool} cho I/O chặn).
 */
@Slf4j
@Component
public class CarrierRouter {

    static final long QUOTE_TIMEOUT_SECONDS = 3;
    private static final int QUOTE_THREADS = 8;

    private final List<CarrierGateway> gateways;
    private final VendorShippingConfigRepository configs;
    private final ExecutorService pool;

    public CarrierRouter(List<CarrierGateway> gateways, VendorShippingConfigRepository configs) {
        this.gateways = gateways;   // Spring xếp theo @Order — adapter thật trước bản giả lập
        this.configs = configs;
        AtomicInteger seq = new AtomicInteger();
        this.pool = Executors.newFixedThreadPool(QUOTE_THREADS, r -> {
            Thread t = new Thread(r, "carrier-quote-" + seq.incrementAndGet());
            t.setDaemon(true);
            return t;
        });
    }

    @PreDestroy
    void shutdown() {
        pool.shutdownNow();
    }

    public List<Quote> quotes(Parcel p) {
        List<CarrierType> enabled = enabled(p.vendorId());
        List<CompletableFuture<Quote>> futures = enabled.stream()
                .map(c -> CompletableFuture.supplyAsync(() -> gateway(c.name()).quote(c.name(), p), pool)
                        .orTimeout(QUOTE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                        .exceptionally(e -> {
                            log.warn("Bỏ hãng {} khi báo giá đơn {}: {}", c, p.code(), e.toString());
                            return null;
                        }))
                .toList();
        List<Quote> quotes = futures.stream().map(CompletableFuture::join).filter(Objects::nonNull).toList();
        if (quotes.isEmpty()) {
            if (!enabled.contains(CarrierType.GHN)) {
                throw new BusinessException(ErrorCode.NO_CARRIER);
            }
            return List.of(new Quote(CarrierType.GHN.name(), p.checkoutFee(), 2, true));
        }
        int fastest = quotes.stream().mapToInt(Quote::estimatedDays).min().orElseThrow();
        Quote best = quotes.stream().filter(q -> q.estimatedDays() <= fastest + 1)
                .min(Comparator.comparingLong(Quote::fee)).orElseThrow();
        return quotes.stream()
                .map(q -> new Quote(q.carrier(), q.fee(), q.estimatedDays(), q == best)).toList();
    }

    /**
     * Tạo vận đơn chiều đi: shop chỉ định hãng (phải đang bật) → gọi thẳng hãng đó; không chỉ định → hãng đề xuất.
     *
     * @throws BusinessException {@code 409 GNE-LOG-4092} hãng không bật / không có hãng; {@code 502 GNE-LOG-5021} hãng lỗi
     */
    public Waybill create(Parcel parcel, String requested) {
        String carrier;
        if (requested == null || requested.isBlank()) {
            carrier = quotes(parcel).stream().filter(Quote::isSelected).findFirst().orElseThrow().carrier();
        } else {
            CarrierType type = parse(requested);
            if (type == null || !enabled(parcel.vendorId()).contains(type)) {
                throw new BusinessException(ErrorCode.NO_CARRIER, "Shop chưa bật đơn vị vận chuyển " + requested + ".");
            }
            carrier = type.name();
        }
        return createWith(carrier, parcel);
    }

    /** Tạo vận đơn với đúng hãng chỉ định, không xét cấu hình shop (vận đơn chiều về dùng hãng của đơn gốc — C8 D7). */
    public Waybill createWith(String carrier, Parcel parcel) {
        try {
            return gateway(carrier).create(carrier, parcel);
        } catch (RuntimeException e) {
            log.warn("Hãng {} lỗi khi tạo vận đơn {}: {}", carrier, parcel.code(), e.toString());
            throw new BusinessException(ErrorCode.CARRIER_FAILED);
        }
    }

    /** Trạng thái hiện tại của vận đơn ở hãng (ShipmentSyncJob — D14). */
    public Optional<Tracking> detail(String carrier, String trackingCode, Integer shopId) {
        return gateway(carrier).detail(carrier, trackingCode, shopId);
    }

    private List<CarrierType> enabled(long vendorId) {
        VendorShippingConfig config = configs.findByVendorId(vendorId)
                .orElseGet(() -> VendorShippingConfig.builder().build());   // chưa cấu hình → mặc định GHN + GHTK
        return Arrays.stream(CarrierType.values()).filter(config::supports).toList();
    }

    private CarrierGateway gateway(String carrier) {
        return gateways.stream().filter(g -> g.serves(carrier)).findFirst()
                .orElseThrow(() -> new IllegalStateException("Không có adapter cho hãng " + carrier));
    }

    private static CarrierType parse(String carrier) {
        try {
            return CarrierType.valueOf(carrier.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
