// Cổng ký quỹ của đơn (UC-ORD-10, 11, 12; plan 2026-11-30 C5 Q11) — order khai, payment cài (order không import payment)
package com.genie.order.order.application;

import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * Mọi hàm ghi chạy TRONG transaction của order ({@code MANDATORY} ở bản cài) — trạng thái đơn và tiền đổi cùng nhau. Thứ tự
 * khóa luôn là dòng đơn trước, ký quỹ sau (Q16). Bản mặc định ({@link OrderPorts}) ném lỗi — không bao giờ âm thầm bỏ qua
 * giải ngân.
 */
public interface OrderEscrowGateway {

    /** Ký quỹ nhìn từ đơn. {@code status} ∈ {@code PENDING_FUNDING, HELD, FROZEN, RELEASED, REFUNDED, DISPUTED}. */
    record EscrowView(String status, OffsetDateTime releaseEligibleAt) {

        public boolean held() {
            return "HELD".equals(status);
        }

        public boolean pendingFunding() {
            return "PENDING_FUNDING".equals(status);
        }
    }

    Optional<EscrowView> of(long orderId);

    /** Giải ngân ngay cho shop (đơn đã {@code COMPLETED}); {@code false} khi ký quỹ không còn {@code HELD} / chưa đủ tiền. */
    boolean releaseNow(long orderId, OffsetDateTime now);

    /** Đóng ký quỹ chưa có tiền của đơn COD bị hủy; không có ký quỹ hoặc đã có tiền → không làm gì. */
    void closeUnfunded(long orderId);

    /** Đóng ký quỹ đơn COD chưa thu mà hàng đã đi rồi về shop: sàn chịu phí hai lượt ship (policy 10.3, 10.5). */
    void closeReturned(long orderId);

    /** Shop chịu phí vận đơn giao lại (plan 2026-12-18): trừ vào tiền shop khi giải ngân; không có ký quỹ → bỏ qua. */
    void chargeShopShipping(long orderId, long fee);
}
