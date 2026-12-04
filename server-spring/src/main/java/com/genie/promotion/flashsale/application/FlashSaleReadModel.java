package com.genie.promotion.flashsale.application;

import com.genie.catalog.product.application.VariantFacade;
import com.genie.catalog.product.application.VariantFacade.VariantLine;
import com.genie.promotion.flashsale.domain.FlashSaleItem;
import com.genie.promotion.voucher.application.VoucherReadModel;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/** Đọc dữ liệu catalog / shop cho Flash Sale theo lô (cạnh {@code promotion → catalog} đã có). */
@Component
public class FlashSaleReadModel {

    private final NamedParameterJdbcTemplate jdbc;
    private final VariantFacade variants;
    private final VoucherReadModel shops;

    public FlashSaleReadModel(NamedParameterJdbcTemplate jdbc, VariantFacade variants, VoucherReadModel shops) {
        this.jdbc = jdbc;
        this.variants = variants;
        this.shops = shops;
    }

    public Map<Long, VariantLine> variantsOf(Collection<FlashSaleItem> items) {
        return variants.lines(items.stream().map(FlashSaleItem::getProductVariantId).filter(Objects::nonNull).distinct()
                .toList());
    }

    public Map<Long, VariantLine> variants(Collection<Long> ids) {
        return variants.lines(ids);
    }

    public Map<Long, VoucherReadModel.ShopRef> shopsOf(Collection<Long> vendorUserIds) {
        return shops.shopRefs(vendorUserIds.stream().filter(Objects::nonNull).distinct().toList());
    }

    /** Biến thể còn bán, còn tồn của các sản phẩm PUBLISHED của một shop (ô chọn SKU — 10.7). */
    public List<Long> sellableVariantIds(long vendorUserId, int limit) {
        return jdbc.queryForList("""
                SELECT v.id FROM product_variants v JOIN products p ON p.id = v.product_id
                WHERE p.vendor_id = :vid AND p.status = 'PUBLISHED' AND v.deleted_at IS NULL
                  AND v.stock_count - v.reserved_count > 0
                ORDER BY p.id DESC, v.id LIMIT :limit""",
                new MapSqlParameterSource("vid", vendorUserId).addValue("limit", limit), Long.class);
    }

    /** Biến thể duy nhất còn bán của một sản phẩm của shop (đăng ký bằng {@code product_id}); nhiều / không có → null. */
    public Long onlyVariantOf(long vendorUserId, long productId) {
        List<Long> ids = jdbc.queryForList("""
                SELECT v.id FROM product_variants v JOIN products p ON p.id = v.product_id
                WHERE p.id = :pid AND p.vendor_id = :vid AND v.deleted_at IS NULL ORDER BY v.id LIMIT 2""",
                new MapSqlParameterSource("pid", productId).addValue("vid", vendorUserId), Long.class);
        return ids.size() == 1 ? ids.get(0) : null;
    }

    /** Số item mỗi chiến dịch theo trạng thái — {@code campaignId → {all, approved, pending}}. */
    public Map<Long, long[]> itemCounts(Collection<Long> campaignIds) {
        Map<Long, long[]> out = new HashMap<>();
        if (campaignIds.isEmpty()) {
            return out;
        }
        jdbc.query("""
                SELECT campaign_id, count(*) AS n, count(*) FILTER (WHERE status = 'APPROVED') AS a,
                       count(*) FILTER (WHERE status = 'PENDING') AS p
                FROM flash_sale_items WHERE campaign_id IN (:ids) GROUP BY campaign_id""",
                new MapSqlParameterSource("ids", campaignIds),
                rs -> { out.put(rs.getLong(1), new long[] {rs.getLong(2), rs.getLong(3), rs.getLong(4)}); });
        return out;
    }

    /** Số item của một shop trong mỗi chiến dịch. */
    public Map<Long, Long> vendorItemCounts(long vendorUserId, Collection<Long> campaignIds) {
        Map<Long, Long> out = new HashMap<>();
        if (campaignIds.isEmpty()) {
            return out;
        }
        jdbc.query("SELECT campaign_id, count(*) FROM flash_sale_items WHERE vendor_id = :vid AND campaign_id IN (:ids) "
                        + "GROUP BY campaign_id", new MapSqlParameterSource("vid", vendorUserId).addValue("ids", campaignIds),
                rs -> { out.put(rs.getLong(1), rs.getLong(2)); });
        return out;
    }
}
