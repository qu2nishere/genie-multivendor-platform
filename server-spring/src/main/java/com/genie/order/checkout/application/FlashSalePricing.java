package com.genie.order.checkout.application;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * Cổng giá Flash Sale khi mua (UC-PRO-06 b3; plan C6 D16). Module {@code promotion} cài; bản mặc định
 * ({@link CheckoutPorts}) không có ưu đãi nào. {@link CheckoutPricer} tính <b>một</b> đơn vị đầu của dòng theo
 * {@code price} (giới hạn 1 suất / người / sản phẩm / chiến dịch), phần còn lại giá thường.
 */
public interface FlashSalePricing {

    /**
     * Ưu đãi Flash Sale đang chạy của một biến thể. {@code remaining} = suất còn (đã trừ giữ chỗ);
     * {@code alreadyClaimed} = người gọi đã giữ / mua suất này → không được giá Flash nữa.
     */
    record FlashOffer(long itemId, long campaignId, long variantId, long price, int remaining, OffsetDateTime endsAt,
                      boolean alreadyClaimed) {

        /** Người gọi còn được mua giá Flash (còn suất, chưa mua). */
        public boolean usable() {
            return remaining > 0 && !alreadyClaimed;
        }
    }

    /** Ưu đãi theo {@code variantId}; biến thể không có trong chiến dịch {@code ACTIVE} thì không có trong kết quả. */
    Map<Long, FlashOffer> offersFor(long userId, Collection<Long> variantIds, OffsetDateTime now);
}
