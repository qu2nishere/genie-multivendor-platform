package com.genie.shipping.fee.application;

import com.genie.common.cache.JsonCache;
import com.genie.shipping.shipment.domain.CarrierType;
import com.genie.shipping.shipment.domain.VendorShippingConfig;
import com.genie.shipping.shipment.domain.VendorShippingConfigRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tính phí vận chuyển một kiện theo các hãng shop đang bật — UC-ORD-06 (plan C2 3.2, D4–D7). Cửa của module
 * {@code shipping} cho {@code order}. Người mua có thể so sánh phí / ETA giữa các hãng shop bật và chọn hãng mong muốn
 * ngay ở bước Thanh toán.
 */
@Component
public class ShippingFeeQuoter {

    private static final Logger log = LoggerFactory.getLogger(ShippingFeeQuoter.class);
    static final Duration CACHE_TTL = Duration.ofMinutes(10);

    private final VendorShippingConfigRepository configs;
    private final ObjectProvider<GhnFeeClient> ghn;
    private final ObjectProvider<GhtkFeeClient> ghtk;
    private final JsonCache cache;

    @Autowired
    public ShippingFeeQuoter(VendorShippingConfigRepository configs, ObjectProvider<GhnFeeClient> ghn,
                             ObjectProvider<GhtkFeeClient> ghtk, JsonCache cache) {
        this.configs = configs;
        this.ghn = ghn;
        this.ghtk = ghtk;
        this.cache = cache;
    }

    ShippingFeeQuoter(VendorShippingConfigRepository configs, ObjectProvider<GhnFeeClient> ghn, JsonCache cache) {
        this(configs, ghn, null, cache);
    }

    @Transactional(readOnly = true)
    public ShippingQuote quote(Parcel p) {
        return quote(p, null);
    }

    @Transactional(readOnly = true)
    public ShippingQuote quote(Parcel p, String requestedCarrier) {
        VendorShippingConfig cfg = configs.findByVendorId(p.vendorUserId())
                .orElseGet(() -> VendorShippingConfig.builder().build());
        // Shop tự miễn ship (policy 5.2): mọi món Seller-paid, hoặc tiền hàng TRƯỚC voucher đạt ngưỡng của shop. Miễn với
        // mọi hãng khách chọn; kiện trộn thì khách chỉ trả phí của phần món thường.
        Long threshold = p.allSellerPays() ? Long.valueOf(0L) : threshold(cfg);
        boolean freeByShop = threshold != null && p.subtotal() >= threshold;
        Parcel buyerOnly = freeByShop ? null : p.forBuyerOnly();

        List<CarrierType> enabled = enabledCarriers(cfg);
        List<Candidate> candidates = new ArrayList<>();
        for (CarrierType carrier : enabled) {
            Fee fee = carrierFee(p, carrier);
            if (fee.unavailable()) {
                // GHN báo tuyến không hỗ trợ khi dùng HTTP thật → báo không giao được cho địa chỉ này
                if (carrier == CarrierType.GHN && requestedCarrier == null) {
                    return new ShippingQuote(0, 0, false, false, true, threshold);
                }
                continue;
            }
            long customerFee = fee.amount();
            boolean estimated = fee.estimated();
            if (freeByShop) {
                customerFee = 0L;
            } else if (buyerOnly != null) {
                Fee buyerFee = carrierFee(buyerOnly, carrier);
                if (!buyerFee.unavailable()) {
                    customerFee = Math.min(buyerFee.amount(), fee.amount());
                    estimated = estimated || buyerFee.estimated();
                }
            }
            candidates.add(new Candidate(carrier, fee.amount(), customerFee, estimatedDays(carrier), estimated));
        }

        if (candidates.isEmpty()) {
            return new ShippingQuote(0, 0, false, false, true, threshold);
        }

        Candidate chosen = pickCarrier(candidates, requestedCarrier);
        List<ShippingQuote.CarrierOption> options = candidates.stream()
                .sorted(Comparator.comparingLong(Candidate::customerFee)
                        .thenComparingInt(Candidate::estimatedDays))
                .map(c -> new ShippingQuote.CarrierOption(c.carrier().name(), c.carrierFee(), c.customerFee(),
                        c.estimatedDays(), c.estimated(), c.carrier() == chosen.carrier()))
                .toList();

        return new ShippingQuote(chosen.carrierFee(), chosen.customerFee(), freeByShop, chosen.estimated(), false,
                threshold, chosen.carrier().name(), options);
    }

    private record Fee(long amount, boolean estimated, boolean unavailable) {
    }

    private record Candidate(CarrierType carrier, long carrierFee, long customerFee, int estimatedDays,
                             boolean estimated) {
    }

    private List<CarrierType> enabledCarriers(VendorShippingConfig cfg) {
        // Bỏ GENIE_EXPRESS vì checkout chưa lưu tọa độ lat/lng (nhất quán với StubCarrierGateway & SellerShipments)
        List<CarrierType> list = Arrays.stream(CarrierType.values())
                .filter(c -> c != CarrierType.GENIE_EXPRESS && cfg.supports(c))
                .toList();
        return list.isEmpty() ? List.of(CarrierType.GHN) : list;
    }

    private static Candidate pickCarrier(List<Candidate> candidates, String requested) {
        if (requested != null && !requested.isBlank()) {
            String normalized = requested.trim().toUpperCase(Locale.ROOT);
            for (Candidate c : candidates) {
                if (c.carrier().name().equals(normalized)) {
                    return c;
                }
            }
        }
        // Mặc định ưu tiên GHN nếu shop bật (cước thực tế & giao nhanh 2 ngày); không bật GHN thì chọn hãng rẻ nhất
        for (Candidate c : candidates) {
            if (c.carrier() == CarrierType.GHN) {
                return c;
            }
        }
        return candidates.stream()
                .min(Comparator.comparingLong(Candidate::customerFee).thenComparingInt(Candidate::estimatedDays))
                .orElse(candidates.get(0));
    }

    private Fee carrierFee(Parcel p, CarrierType carrier) {
        if (carrier == CarrierType.GHN) {
            return ghnFee(p);
        }
        if (carrier == CarrierType.GHTK) {
            return ghtkFee(p);
        }
        long base = FlatFeeTable.fee(p.fromProvinceId(), p.toProvinceId());
        long amount = switch (carrier) {
            case VIETTEL_POST -> base + 1_000L;
            case JNT_EXPRESS -> base + 2_000L;
            default -> base;
        };
        return new Fee(amount, p.fromProvinceId() == null, false);
    }

    private static int estimatedDays(CarrierType carrier) {
        return switch (carrier) {
            case GENIE_EXPRESS -> 1;
            case GHN -> 2;
            case GHTK, VIETTEL_POST -> 3;
            case JNT_EXPRESS -> 4;
        };
    }

    private Fee ghnFee(Parcel p) {
        long flat = FlatFeeTable.fee(p.fromProvinceId(), p.toProvinceId());
        if (p.fromProvinceId() == null) {
            return new Fee(flat, true, false);
        }
        GhnFeeClient client = ghn.getIfAvailable();
        if (client == null) {
            return new Fee(flat, false, false);
        }
        if (p.ghnShopId() == null || p.toWardCode() == null || p.toWardCode().isBlank()) {
            return new Fee(flat, true, false);
        }
        try {
            Long amount = cache.getOrLoad("shipping:fee:" + hash(p), cache.type(Long.class), CACHE_TTL,
                    () -> client.fee(p));
            return new Fee(amount, false, false);
        } catch (GhnFeeClient.RouteNotSupportedException e) {
            return new Fee(0, false, true);
        } catch (RuntimeException e) {
            log.warn("GHN tính phí lỗi cho shop {} → dùng bảng phí dự phòng: {}", p.vendorUserId(), e.getMessage());
            return new Fee(flat, true, false);
        }
    }

    private Fee ghtkFee(Parcel p) {
        long flat = Math.max(0L, FlatFeeTable.fee(p.fromProvinceId(), p.toProvinceId()) - 2_000L);
        if (p.fromProvinceId() == null) {
            return new Fee(flat, true, false);
        }
        GhtkFeeClient client = ghtk == null ? null : ghtk.getIfAvailable();
        if (client == null) {
            return new Fee(flat, false, false);
        }
        if (p.fromProvince() == null || p.fromProvince().isBlank()
                || p.toProvince() == null || p.toProvince().isBlank()) {
            return new Fee(flat, true, false);
        }
        try {
            Long amount = cache.getOrLoad("shipping:fee:ghtk:" + ghtkHash(p), cache.type(Long.class), CACHE_TTL,
                    () -> client.fee(p));
            return new Fee(amount, false, false);
        } catch (RuntimeException e) {
            log.warn("GHTK tính phí lỗi cho shop {} → dùng bảng phí dự phòng: {}", p.vendorUserId(), e.getMessage());
            return new Fee(flat, true, false);
        }
    }

    /** Ngưỡng freeship của shop (VND, làm tròn lên); NULL = không bật, 0 = miễn mọi đơn. */
    private static Long threshold(VendorShippingConfig cfg) {
        BigDecimal t = cfg.getFreeshipThreshold();
        return t == null || t.signum() < 0 ? null : t.setScale(0, RoundingMode.CEILING).longValueExact();
    }

    /** Khóa cache = SHA-256 các tham số ảnh hưởng tới phí (không đưa tên / SĐT / địa chỉ người nhận vào khóa). */
    static String hash(Parcel p) {
        String raw = String.join("|", String.valueOf(p.ghnShopId()), String.valueOf(p.fromWardCode()),
                p.toWardCode(), String.valueOf(p.weightGrams()), String.valueOf(p.lengthCm()),
                String.valueOf(p.widthCm()), String.valueOf(p.heightCm()), String.valueOf(p.subtotal()));
        return sha256(raw);
    }

    static String ghtkHash(Parcel p) {
        String raw = String.join("|", String.valueOf(p.fromProvince()), String.valueOf(p.fromDistrict()),
                String.valueOf(p.fromWard()), String.valueOf(p.toProvince()), String.valueOf(p.toWard()),
                String.valueOf(p.weightGrams()), String.valueOf(p.subtotal()));
        return sha256(raw);
    }

    private static String sha256(String raw) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
