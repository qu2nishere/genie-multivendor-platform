// GET /seller/search — tìm nhanh trên header Seller Center (API_SPEC 10.1b; UC-LOG-16, UC-CAT-10; plan 2026-12-23 rà soát F07.01)
package com.genie.vendor.shop.application;

import com.genie.catalog.product.application.SellerProductFacade;
import com.genie.catalog.product.application.SellerProductFacade.ProductHit;
import com.genie.vendor.shop.application.SellerOrderSearch.OrderHit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Chỉ dữ liệu của shop người gọi; dưới {@value #MIN_CHARS} ký tự hoặc shop chưa {@code VERIFIED} → hai nhóm rỗng. */
@Service
public class SellerQuickSearchService {

    static final int MIN_CHARS = 2;
    static final int MAX_PER_GROUP = 5;

    public record Hits(List<OrderHit> orders, List<ProductHit> products) {
        static final Hits NONE = new Hits(List.of(), List.of());
    }

    private final SellerContext sellers;
    private final SellerOrderSearch orders;
    private final SellerProductFacade products;

    public SellerQuickSearchService(SellerContext sellers, SellerOrderSearch orders, SellerProductFacade products) {
        this.sellers = sellers;
        this.orders = orders;
        this.products = products;
    }

    @Transactional(readOnly = true)
    public Hits search(long userId, String q, Integer limit) {
        SellerContext.Seller seller = sellers.current(userId);
        String needle = q == null ? "" : q.trim();
        if (!seller.isVerified() || needle.length() < MIN_CHARS) {
            return Hits.NONE;
        }
        int size = limit == null ? MAX_PER_GROUP : Math.clamp(limit, 1, MAX_PER_GROUP);
        return new Hits(orders.search(seller.vendorUserId(), needle, size),
                products.search(seller.vendorUserId(), needle, size));
    }
}
