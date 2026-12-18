package com.genie.shipping.fee.application;

import java.util.List;

/**
 * Kết quả tính phí một kiện (API 6.8 khối shop).
 *
 * @param carrierFee         phí thật của hãng đã chọn (VND) — sàn / shop trợ khi miễn phí (C3 ghi ký quỹ)
 * @param customerFee        phí khách trả của hãng đã chọn: 0 khi shop miễn phí vận chuyển
 * @param freeByShop         {@code is_free_shipping_by_shop} — đạt ngưỡng freeship của shop hoặc mọi món người bán trả ship
 * @param estimated          {@code is_estimated_fee} — phí tạm tính theo bảng dự phòng (thiếu kho / thiếu mã GHN / GHN lỗi)
 * @param unavailable        không có hãng phục vụ tuyến → {@code unavailable_reason = SHIPPING_UNAVAILABLE}
 * @param freeShipThreshold  ngưỡng freeship của shop (VND); 0 khi mọi món người bán trả ship; NULL = không có
 * @param selectedCarrier    mã hãng vận chuyển đang được chọn (vd {@code GHN}, {@code GHTK}, {@code VIETTEL_POST}, {@code JNT_EXPRESS})
 * @param carriers           danh sách các hãng shop đang bật kèm phí & thời gian giao dự kiến để khách so sánh chọn ở checkout
 */
public record ShippingQuote(long carrierFee, long customerFee, boolean freeByShop, boolean estimated,
                            boolean unavailable, Long freeShipThreshold, String selectedCarrier,
                            List<CarrierOption> carriers) {

    /** Báo giá một đơn vị vận chuyển cho người mua chọn ở bước Thanh toán. */
    public record CarrierOption(String carrier, long carrierFee, long customerFee, int estimatedDays,
                                boolean estimated, boolean selected) {
    }

    public ShippingQuote(long carrierFee, long customerFee, boolean freeByShop, boolean estimated,
                         boolean unavailable, Long freeShipThreshold) {
        this(carrierFee, customerFee, freeByShop, estimated, unavailable, freeShipThreshold, null, List.of());
    }
}
