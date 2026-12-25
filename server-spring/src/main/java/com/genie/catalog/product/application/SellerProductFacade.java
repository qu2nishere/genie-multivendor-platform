// Sản phẩm của shop cho module khác (API_SPEC 10.1b; plan 2026-12-23 rà soát F07.01)
package com.genie.catalog.product.application;

import java.util.List;
import org.springframework.stereotype.Component;

/** Dùng lại câu truy vấn của tab Sản phẩm để hai nơi luôn tìm ra cùng một tập sản phẩm. */
@Component
public class SellerProductFacade {

    public record ProductHit(long id, String name, String imageUrl, String status) {
    }

    private final SellerProductQueryService products;

    public SellerProductFacade(SellerProductQueryService products) {
        this.products = products;
    }

    /** Sản phẩm (chưa xóa) của chủ shop {@code vendorUserId} có tên hoặc SKU chứa {@code q}. */
    public List<ProductHit> search(long vendorUserId, String q, int limit) {
        return products.list(vendorUserId, "ALL", q, 1, limit).items().stream()
                .map(r -> new ProductHit(r.id(), r.name(), r.imageUrl(), r.status())).toList();
    }
}
