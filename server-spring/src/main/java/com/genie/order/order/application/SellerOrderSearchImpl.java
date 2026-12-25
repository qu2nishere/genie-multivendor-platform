// Cài cổng tìm nhanh của Seller Center (API_SPEC 10.1b; plan 2026-12-23 rà soát F07.01)
package com.genie.order.order.application;

import com.genie.vendor.shop.application.SellerOrderSearch;
import java.util.List;
import org.springframework.stereotype.Component;

/** Dùng lại câu truy vấn của tab Đơn hàng để hai nơi luôn tìm ra cùng một tập đơn. */
@Component
public class SellerOrderSearchImpl implements SellerOrderSearch {

    private final SellerOrderQuery orders;

    public SellerOrderSearchImpl(SellerOrderQuery orders) {
        this.orders = orders;
    }

    @Override
    public List<OrderHit> search(long vendorUserId, String q, int limit) {
        return orders.list(vendorUserId, "ALL", q, SellerOrderQuery.Placed.ANY, "NEWEST", 1, limit).page().stream()
                .map(o -> new OrderHit(o.path("id").asLong(), o.path("code").asText(),
                        o.path("customer").path("name").asText(null), o.path("status").asText()))
                .toList();
    }
}
