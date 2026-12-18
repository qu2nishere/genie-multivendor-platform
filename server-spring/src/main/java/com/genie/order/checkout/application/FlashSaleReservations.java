package com.genie.order.checkout.application;

import java.util.List;

/**
 * Cổng giữ / chốt suất Flash Sale khi đặt hàng (UC-PRO-06 b2, b4–5; plan C6 D17). Module {@code promotion} cài; bản
 * mặc định ({@link CheckoutPorts}) không làm gì. Mọi phương thức chạy TRONG transaction của người gọi. Nhả suất khi phiên
 * hết hạn / đơn bị hủy do {@link CheckoutCompensation} của {@code promotion} lo (cùng nơi hoàn voucher / Điểm).
 */
public interface FlashSaleReservations {

    /** Một suất cần giữ: thuộc đơn con nào. */
    record Claim(long itemId, long variantId, long orderId) {
    }

    /**
     * Giữ suất ({@code UPDATE … WHERE còn ≥ 1}). Hết suất → {@code 409 GNE-INV-4091}; người gọi đã có suất của sản phẩm
     * trong chiến dịch → {@code 409 GNE-PRO-4093}. Lỗi ném ra → rollback cả phiên đặt hàng.
     */
    void reserve(long sessionId, long userId, List<Claim> claims);

    /** Chốt các suất đang giữ của phiên thành đã bán (COD ngay khi đặt; online khi cổng báo đã trả tiền). Idempotent. */
    void confirm(long sessionId);
}
