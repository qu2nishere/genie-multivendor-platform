package com.genie.order.checkout.application;

import java.util.List;

/**
 * Cổng hoàn lại những gì phiên checkout đã "tiêu" khi phiên bị hủy vì quá hạn thanh toán (UC-ORD-08; plan C2 D13): lượt
 * dùng voucher, Điểm Genie, suất Flash Sale. Chuỗi C6 (UC-PRO-04, PRO-06, PRO-10) cài bản thật; bản mặc định
 * ({@link CheckoutPorts}) không làm gì vì C2 chưa trừ các thứ đó. Gọi TRONG transaction hủy phiên.
 */
public interface CheckoutCompensation {

    void onExpired(long sessionId, long userId, List<Long> orderIds);

    /**
     * Khách hủy cả nhóm đơn chưa thanh toán (API 6.13 — UC-ORD-10; plan C5 Q8): hoàn như khi phiên hết hạn. Gọi TRONG
     * transaction hủy phiên.
     */
    default void onSessionCancelled(long sessionId, long userId, List<Long> orderIds) {
        onExpired(sessionId, userId, orderIds);
    }

    /**
     * Một đơn con đã chốt (đã trả tiền / COD) bị hủy (UC-ORD-10; plan C5 Q10): hoàn voucher shop / Điểm theo phần phân bổ của
     * đơn; voucher sàn chỉ khi mọi đơn con của phiên đã hủy (luật C6). C2 chưa trừ gì nên mặc định không làm gì. Gọi TRONG
     * transaction hủy đơn. {@code sessionId} NULLABLE.
     */
    default void onOrderCancelled(Long sessionId, long userId, long orderId) {
    }
}
