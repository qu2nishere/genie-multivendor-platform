package com.genie.promotion.flashsale.application;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** Hình dạng phản hồi Flash Sale (API 10.7, 11.15; plan C6 D12, D13) — tiền là số nguyên VND, JSON snake_case. */
public final class FlashSaleViews {

    private FlashSaleViews() {
    }

    /** Dòng danh sách chiến dịch (Admin). */
    public record CampaignRow(long id, String name, OffsetDateTime startsAt, OffsetDateTime endsAt,
                              LocalDate registrationDeadline, int maxItemsPerShop, String status, long itemCount,
                              long approvedCount, long pendingCount) {
    }

    /** Một sản phẩm đăng ký trong chiến dịch (Admin). */
    public record AdminItem(long id, long productId, Long variantId, String productName, String variantName,
                            String imageUrl, Long shopId, String shopName, long referencePrice, long flashPrice,
                            int flashStock, int soldCount, int reservedCount, int stock, String status,
                            boolean meetsDiscountRule, String reviewNote) {
    }

    /** Chi tiết chiến dịch (Admin). */
    public record CampaignDetail(long id, String name, OffsetDateTime startsAt, OffsetDateTime endsAt,
                                 LocalDate registrationDeadline, int maxItemsPerShop, String status,
                                 List<AdminItem> items) {
    }

    /** Chiến dịch shop đăng ký được (Seller). */
    public record RegistrableCampaign(long id, String name, OffsetDateTime startsAt, OffsetDateTime endsAt,
                                      LocalDate registrationDeadline, int maxItemsPerShop, long registeredCount,
                                      String status) {
    }

    /** Sản phẩm / SKU shop chọn được (Seller). */
    public record EligibleProduct(long productId, long variantId, String name, String variantName, String imageUrl,
                                  long referencePrice, long maxFlashPrice, int stock) {
    }

    /** Sản phẩm shop đã đăng ký (Seller). */
    public record SellerItem(long id, long productId, Long variantId, String name, String variantName, long flashPrice,
                             int flashStock, int soldCount, String status, String reviewNote) {
    }
}
