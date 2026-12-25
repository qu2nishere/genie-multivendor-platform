package com.genie.promotion.flashsale.application;

import com.genie.catalog.product.application.Pricing;
import com.genie.catalog.product.application.ProductCard;
import com.genie.catalog.product.application.ProductCardAssembler;
import com.genie.common.cache.JsonCache;
import com.genie.common.error.InvalidRequestException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * {@code GET /public/flash-sales/current} — khối FLASH SALE trang chủ (API 5.16; UC-PRO-06; plan C6 D18): chiến dịch sàn
 * đang chạy (hoặc chiến dịch sắp mở trong 24 giờ — {@code upcoming = true}), mỗi sản phẩm là {@code $ProductCard} với giá
 * Flash ({@code price}), giá thường ({@code original_price}), {@code flash_sale {sold_count, total_count}}. Cache Redis 30
 * giây; xóa khi mở / đóng / lên lịch. Chỉ lấy sản phẩm còn bán của shop còn hoạt động (plan 2026-12-24 SL01.08);
 * hàng vừa bị ẩn / khóa biến khỏi khối chậm nhất sau một vòng cache.
 */
@Service
public class PublicFlashSaleService {

    static final Duration TTL = Duration.ofSeconds(30);
    static final String CACHE_PREFIX = "promotion:flash:current:";
    static final int MAX_LIMIT = 24;

    private final NamedParameterJdbcTemplate jdbc;
    private final ProductCardAssembler cards;
    private final JsonCache cache;
    private final Clock clock;

    public PublicFlashSaleService(NamedParameterJdbcTemplate jdbc, ProductCardAssembler cards, JsonCache cache,
                                  Clock clock) {
        this.jdbc = jdbc;
        this.cards = cards;
        this.cache = cache;
        this.clock = clock;
    }

    public record FlashItem(long variantId, long flashPrice, int soldCount, int totalCount) {
    }

    /** Phản hồi 5.16 ({@code items} theo thứ tự đăng ký; một sản phẩm nhiều biến thể → lấy giá Flash thấp nhất). */
    public record Current(long id, String name, OffsetDateTime startsAt, OffsetDateTime endsAt, boolean upcoming,
                          List<ProductCard> items, Map<Long, FlashItem> variants) {
    }

    @Transactional(readOnly = true)
    public Current current(Integer limit) {
        int n = limit == null ? 6 : limit;
        if (n < 1 || n > MAX_LIMIT) {
            throw InvalidRequestException.of("limit", "OUT_OF_RANGE", limit, "limit từ 1 đến 24.");
        }
        return cache.getOrLoad(CACHE_PREFIX + n, cache.type(Current.class), TTL, () -> load(n));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onChanged(FlashSaleChangedEvent e) {
        cache.evictPrefix(CACHE_PREFIX);
    }

    private Current load(int limit) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        MapSqlParameterSource p = new MapSqlParameterSource("now", Timestamp.from(now.toInstant()))
                .addValue("soon", Timestamp.from(now.plusHours(24).toInstant()));
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, title, starts_at, ends_at, status FROM flash_sale_campaigns
                WHERE vendor_id IS NULL AND ((status = 'ACTIVE' AND starts_at <= :now AND ends_at > :now)
                   OR (status = 'SCHEDULED' AND starts_at > :now AND starts_at <= :soon))
                ORDER BY CASE WHEN status = 'ACTIVE' THEN 0 ELSE 1 END, starts_at, id LIMIT 1""", p);
        if (rows.isEmpty()) {
            return null;   // không có chiến dịch → data: null (ẩn khối) — không cache
        }
        Map<String, Object> c = rows.get(0);
        long id = ((Number) c.get("id")).longValue();
        Map<Long, long[]> byProduct = new LinkedHashMap<>();   // product → {variant, flashPrice, sold, total}
        jdbc.query("""
                SELECT i.product_id, i.product_variant_id, i.flash_price, i.sold_count, i.flash_stock
                FROM flash_sale_items i JOIN products p ON p.id = i.product_id
                JOIN vendor_profiles vp ON vp.user_id = p.vendor_id JOIN users u ON u.id = p.vendor_id
                WHERE i.campaign_id = :id AND i.status = 'APPROVED' AND i.product_variant_id IS NOT NULL
                  AND p.status = 'PUBLISHED' AND vp.kyc_status = 'VERIFIED' AND u.status = 'ACTIVE' ORDER BY i.id""",
                new MapSqlParameterSource("id", id), rs -> {
                    long[] r = {rs.getLong(2), rs.getBigDecimal(3).longValue(), rs.getInt(4), rs.getInt(5)};
                    byProduct.merge(rs.getLong(1), r, (a, b) -> a[1] <= b[1] ? a : b);
                });
        List<Long> productIds = new ArrayList<>(byProduct.keySet()).subList(0, Math.min(limit, byProduct.size()));
        List<ProductCard> out = new ArrayList<>();
        Map<Long, FlashItem> variants = new LinkedHashMap<>();
        for (ProductCard card : cards.load(productIds)) {
            long[] r = byProduct.get(card.id());
            long original = Math.max(card.originalPrice() == null ? card.price() : card.originalPrice(), card.price());
            out.add(new ProductCard(card.id(), card.slug(), card.name(), card.imageUrl(), r[1], original,
                    Pricing.discountPercent(r[1], original), card.ratingAvg(), card.soldCount(), card.shop(),
                    card.isFreeShipping(), card.isPreOrder(), card.isShopOnVacation(),
                    new ProductCard.FlashSale((int) r[2], (int) r[3])));
            variants.put(card.id(), new FlashItem(r[0], r[1], (int) r[2], (int) r[3]));
        }
        return new Current(id, (String) c.get("title"), time(c.get("starts_at")), time(c.get("ends_at")),
                "SCHEDULED".equals(c.get("status")), out, variants);
    }

    private static OffsetDateTime time(Object v) {
        if (v instanceof OffsetDateTime o) {
            return o.atZoneSameInstant(FlashSaleAdminService.VN).toOffsetDateTime();
        }
        if (v instanceof Timestamp t) {
            return t.toInstant().atOffset(ZoneOffset.UTC).atZoneSameInstant(FlashSaleAdminService.VN).toOffsetDateTime();
        }
        return null;
    }
}
