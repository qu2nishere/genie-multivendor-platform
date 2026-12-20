package com.genie.shipping.fee.application;

/**
 * Một kiện hàng của một shop cần tính phí (UC-ORD-06; plan C2 3.2, O11.01). Địa giới 2 cấp (sau 01/07/2025): GHN lấy
 * kho gửi theo mã shop GHN ({@code ghnShopId} — header {@code ShopId}), điểm nhận theo mã phường mới của sổ địa chỉ
 * (master-data v3) — không cần mã quận ở đầu nào (spike D4, progress C2 mục 7).
 *
 * @param vendorUserId   {@code users.id} của chủ shop (đọc ngưỡng freeship)
 * @param fromProvinceId tỉnh kho lấy hàng; NULL = shop chưa cấu hình kho (D5) — chỉ dùng chọn bảng phí dự phòng
 * @param ghnShopId      mã shop GHN; NULL = chưa đăng ký GHN → bảng phí dự phòng
 * @param toProvinceId   tỉnh người nhận (mã v3) — chọn bảng phí dự phòng
 * @param toWardCode     mã phường người nhận (mã v3, dạng chuỗi) — gửi GHN với {@code is_new_to_address: true}
 * @param toName         tên người nhận — GHN đòi khi xem trước đơn
 * @param toPhone        SĐT người nhận
 * @param toAddress      địa chỉ đầy đủ người nhận (số nhà, phường, tỉnh)
 * @param weightGrams    tổng khối lượng (gram)
 * @param lengthCm       kích thước lớn nhất của các món; NULL = bỏ qua
 * @param subtotal       tạm tính tiền hàng của shop (VND) — so ngưỡng freeship, khai giá bảo hiểm
 * @param allSellerPays  mọi sản phẩm của kiện có {@code shipping_payer = SELLER}
 * @param buyerPortion   phần hàng {@code shipping_payer = BUYER} khi kiện trộn lẫn {@code SELLER} và {@code BUYER};
 *                       {@code null} khi mọi món cùng một bên trả ship
 */
public record Parcel(long vendorUserId, Integer fromProvinceId, Integer ghnShopId, int toProvinceId, String toWardCode,
                     String toName, String toPhone, String toAddress, int weightGrams, Integer lengthCm,
                     Integer widthCm, Integer heightCm, long subtotal, boolean allSellerPays,
                     BuyerPortion buyerPortion, String fromProvince, String fromDistrict, String fromWard,
                     String toProvince, String toWard, String fromWardCode, String fromName, String fromPhone,
                     String fromAddress) {

    /** Phần kiện chỉ gồm các món người mua chịu ship — dùng tính phí khách trả khi kiện trộn lẫn. */
    public record BuyerPortion(int weightGrams, Integer lengthCm, Integer widthCm, Integer heightCm, long subtotal) {
    }

    public Parcel(long vendorUserId, Integer fromProvinceId, Integer ghnShopId, int toProvinceId, String toWardCode,
                  String toName, String toPhone, String toAddress, int weightGrams, Integer lengthCm,
                  Integer widthCm, Integer heightCm, long subtotal, boolean allSellerPays) {
        this(vendorUserId, fromProvinceId, ghnShopId, toProvinceId, toWardCode, toName, toPhone, toAddress,
                weightGrams, lengthCm, widthCm, heightCm, subtotal, allSellerPays, null,
                null, null, null, null, null, null, null, null, null);
    }

    public Parcel(long vendorUserId, Integer fromProvinceId, Integer ghnShopId, int toProvinceId, String toWardCode,
                  String toName, String toPhone, String toAddress, int weightGrams, Integer lengthCm,
                  Integer widthCm, Integer heightCm, long subtotal, boolean allSellerPays,
                  BuyerPortion buyerPortion) {
        this(vendorUserId, fromProvinceId, ghnShopId, toProvinceId, toWardCode, toName, toPhone, toAddress,
                weightGrams, lengthCm, widthCm, heightCm, subtotal, allSellerPays, buyerPortion,
                null, null, null, null, null, null, null, null, null);
    }

    public Parcel(long vendorUserId, Integer fromProvinceId, Integer ghnShopId, int toProvinceId, String toWardCode,
                  String toName, String toPhone, String toAddress, int weightGrams, Integer lengthCm,
                  Integer widthCm, Integer heightCm, long subtotal, boolean allSellerPays,
                  BuyerPortion buyerPortion, String fromProvince, String fromDistrict, String fromWard,
                  String toProvince, String toWard) {
        this(vendorUserId, fromProvinceId, ghnShopId, toProvinceId, toWardCode, toName, toPhone, toAddress,
                weightGrams, lengthCm, widthCm, heightCm, subtotal, allSellerPays, buyerPortion,
                fromProvince, fromDistrict, fromWard, toProvince, toWard, null, null, null, null);
    }

    /** Kiện con chỉ gồm các món người mua chịu ship ({@code null} khi không trộn lẫn). */
    public Parcel forBuyerOnly() {
        if (buyerPortion == null) {
            return null;
        }
        return new Parcel(vendorUserId, fromProvinceId, ghnShopId, toProvinceId, toWardCode, toName, toPhone,
                toAddress, buyerPortion.weightGrams(), buyerPortion.lengthCm(), buyerPortion.widthCm(),
                buyerPortion.heightCm(), buyerPortion.subtotal(), false, null,
                fromProvince, fromDistrict, fromWard, toProvince, toWard,
                fromWardCode, fromName, fromPhone, fromAddress);
    }
}
