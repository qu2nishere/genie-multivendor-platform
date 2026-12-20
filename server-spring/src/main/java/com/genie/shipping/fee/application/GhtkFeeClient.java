package com.genie.shipping.fee.application;

/**
 * Cổng gọi API phí GHTK {@code GET /services/shipment/fee} (UC-ORD-06). Chỉ có cài đặt khi {@code GHTK_MODE=http}
 * ({@code HttpGhtkFeeClient}); không có bean → {@link ShippingFeeQuoter} dùng bảng phí dự phòng.
 */
public interface GhtkFeeClient {

    /**
     * Tổng cước vận chuyển GHTK (VND, đã gồm phụ phí / bảo hiểm theo {@code fee.fee}). Lỗi mạng / timeout / phản hồi
     * không hợp lệ → {@link RuntimeException} (quoter chuyển sang bảng dự phòng).
     */
    long fee(Parcel parcel);
}
