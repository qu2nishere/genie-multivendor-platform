package com.genie.catalog.product.application;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Khối {@code flash_sale} ở chi tiết sản phẩm (API 5.6; UC-PRO-06): giá Flash thấp nhất, tổng đã bán / tổng suất (thanh
 * "Đã bán x/y"), giờ kết thúc, giới hạn 1 suất / người, và ưu đãi theo từng biến thể.
 */
public record FlashSaleInfo(long flashPrice, int soldCount, int totalCount, OffsetDateTime endsAt, int perUserLimit,
                            long variantId, List<VariantOffer> variants) {

    public record VariantOffer(long variantId, long flashPrice, int soldCount, int totalCount, int remaining,
                               OffsetDateTime endsAt) {
    }
}
