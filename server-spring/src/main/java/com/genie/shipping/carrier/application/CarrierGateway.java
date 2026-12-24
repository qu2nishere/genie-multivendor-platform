// Cổng một hãng vận chuyển (plan C4 D5, H04.01; UC-LOG-15 b5) — adapter đặt ở shipping/carrier/infra
package com.genie.shipping.carrier.application;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Mỗi hãng một cài đặt; {@link CarrierRouter} chọn cài đặt đầu tiên (theo {@code @Order}) có {@link #serves(String)}.
 * Trạng thái hãng chuẩn hóa ở {@code shipping.shipment.application.CarrierStatusMapper}.
 */
public interface CarrierGateway {

    /**
     * Kiện hàng gửi hãng.
     *
     * @param code        mã khách hàng gửi hãng ({@code client_order_code}) — mã đơn {@code TR-…}, chiều về thêm hậu tố
     * @param shopId      {@code vendor_profiles.ghn_shop_id} (chỉ GHN cần)
     * @param origin      mã tỉnh kho lấy hàng; {@code destination} = mã tỉnh người nhận
     * @param address     snapshot địa chỉ người nhận ({@code orders.shipping_address_snapshot_json})
     * @param weight      gram; {@code length / width / height} cm
     * @param cod         tiền thu hộ (0 = không COD)
     * @param checkoutFee phí ship khách đã trả — dùng làm phí dự phòng khi mọi hãng lỗi (D6)
     * @param goodsValue  tiền hàng trước giảm giá — giá trị khai với hãng, là mức đền khi mất hàng
     * @param from        tọa độ kho (nullable — Genie Express cần, TLCN chưa lưu)
     * @param to          tọa độ người nhận (nullable)
     */
    record Parcel(long orderId, long vendorId, String code, Integer shopId, Integer origin, int destination,
                  JsonNode address, int weight, int length, int width, int height, long cod, long checkoutFee,
                  long goodsValue, List<Item> items, Coordinates from, Coordinates to) {

        /** Bản sao với mã gửi hãng khác (vận đơn chiều về — mỗi yêu cầu trả hàng một mã riêng). */
        public Parcel withCode(String newCode) {
            return new Parcel(orderId, vendorId, newCode, shopId, origin, destination, address, weight, length, width,
                    height, cod, checkoutFee, goodsValue, items, from, to);
        }
    }

    record Coordinates(double lat, double lng) {
    }

    /** Dòng hàng trên vận đơn — chỉ tên + số lượng, không giá (UC-LOG-02). */
    record Item(String name, String code, int quantity) {
    }

    /** Báo giá một hãng; {@code isSelected} = hãng được đề xuất (D6). */
    record Quote(String carrier, long fee, int estimatedDays, boolean isSelected) {
    }

    /** Vận đơn đã tạo ở hãng; {@code fee} = phí thật hãng tính ({@code shipping_fee_actual}, D7). */
    record Waybill(String carrier, String trackingCode, long fee) {
    }

    /** Trạng thái thô mới nhất hãng trả khi hỏi chi tiết (D14). */
    record Tracking(String status, OffsetDateTime at) {
    }

    /** Cài đặt này phục vụ hãng {@code carrier} ({@code CarrierType.name()}). */
    boolean serves(String carrier);

    Quote quote(String carrier, Parcel parcel);

    /** Tạo vận đơn. Gọi lại cùng {@link Parcel#code()} phải trả lại vận đơn cũ, không tạo thêm (chống vận đơn mồ côi). */
    Waybill create(String carrier, Parcel parcel);

    /** Hỏi trạng thái hiện tại của vận đơn — rỗng khi hãng không hỗ trợ (bản giả lập). */
    default Optional<Tracking> detail(String carrier, String trackingCode, Integer shopId) {
        return Optional.empty();
    }
}
