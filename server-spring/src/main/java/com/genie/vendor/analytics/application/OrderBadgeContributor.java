// Badge "Đơn hàng" của Seller Center (API_SPEC 10.1 badges.orders_to_confirm; plan 2026-12-23 rà soát)
package com.genie.vendor.analytics.application;

import com.genie.vendor.shop.application.SellerBadgeContributor;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class OrderBadgeContributor implements SellerBadgeContributor {

    private final SellerReportQueries reports;

    public OrderBadgeContributor(SellerReportQueries reports) {
        this.reports = reports;
    }

    @Override
    public Map<String, Long> badgesOf(long vendorUserId) {
        return Map.of("orders_to_confirm", reports.ordersToConfirm(vendorUserId));
    }
}
