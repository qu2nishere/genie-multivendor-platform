package com.genie.vendor.shop.application;

import java.util.List;

/**
 * Cổng đảo ngược: nhóm "Đơn hàng" của ô tìm nhanh (API_SPEC 10.1b; plan 2026-12-23 rà soát F07.01). {@code order} đã phụ
 * thuộc {@code vendor} nên {@code vendor} khai cổng, {@code order} cài.
 */
public interface SellerOrderSearch {

    record OrderHit(long id, String code, String customerName, String status) {
    }

    /** Đơn của chủ shop {@code vendorUserId} có mã hoặc tên khách chứa {@code q}, mới nhất trước. */
    List<OrderHit> search(long vendorUserId, String q, int limit);
}
