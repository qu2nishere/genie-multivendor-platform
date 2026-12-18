// vendor cài cổng ReviewShopStats của social (plan 2026-11-28 C7 R02.02 — D6, N3; README mục 3: cạnh vendor → social đã có)
package com.genie.vendor.shop.application;

import com.genie.social.review.application.ReviewShopStats;
import com.genie.vendor.shop.domain.VendorProfile;
import com.genie.vendor.shop.domain.VendorProfileRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Điểm shop = trung bình sao mọi đánh giá ĐANG HIỆN của các sản phẩm shop (UC-CAT-16): khóa hồ sơ shop
 * ({@code FOR UPDATE}) rồi đếm — giống {@code ReviewProductStatsImpl} — và ghi qua {@link VendorProfile#applyRating}.
 * Cache trang shop công khai xóa SAU commit.
 */
@Component
public class ReviewShopStatsImpl implements ReviewShopStats {

    private final VendorProfileRepository profiles;
    private final JdbcTemplate jdbc;
    private final PublicShopService publicShops;

    public ReviewShopStatsImpl(VendorProfileRepository profiles, JdbcTemplate jdbc, PublicShopService publicShops) {
        this.profiles = profiles;
        this.jdbc = jdbc;
        this.publicShops = publicShops;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void recompute(long vendorUserId) {
        VendorProfile shop = profiles.findByUserIdForUpdate(vendorUserId).orElse(null);
        if (shop == null) {
            return;
        }
        Map<String, Object> row = jdbc.queryForMap("""
                SELECT COUNT(*) AS cnt, COALESCE(ROUND(AVG(rating)::numeric, 2), 0) AS avg
                FROM product_reviews WHERE vendor_id = ? AND is_visible = TRUE""", vendorUserId);
        int count = ((Number) row.get("cnt")).intValue();
        BigDecimal avg = new BigDecimal(row.get("avg").toString()).setScale(2, RoundingMode.HALF_UP);
        shop.applyRating(avg, count);
        long shopId = shop.getId();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publicShops.evict(shopId);
                }
            });
        } else {
            publicShops.evict(shopId);
        }
    }
}
