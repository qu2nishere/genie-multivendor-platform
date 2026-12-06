package com.genie.vendor.shop.event;

/**
 * Shop vừa bật / đổi / tắt chế độ tạm nghỉ (UC-VND-19; plan C10 D3–D4). Phát trong transaction ghi {@code vendor_profiles},
 * người nghe dùng {@code AFTER_COMMIT} để xóa cache:
 * <ul>
 *   <li>{@code vendor} — trang shop công khai + trang sản phẩm của shop ({@code VacationCacheEvictListener});</li>
 *   <li>{@code promotion} — voucher công khai của shop và bộ lọc "Shop có voucher".</li>
 * </ul>
 *
 * @param shopId       {@code vendor_profiles.id}
 * @param vendorUserId {@code users.id} của chủ shop
 * @param onVacation   {@code true} khi vừa bật / đổi, {@code false} khi vừa mở bán lại
 */
public record ShopVacationChangedEvent(long shopId, long vendorUserId, boolean onVacation) {
}
