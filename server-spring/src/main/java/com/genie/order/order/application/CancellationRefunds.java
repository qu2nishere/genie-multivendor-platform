// Cổng hoàn tiền đơn online đã trả bị hủy / hoàn hàng (plan C4 D2, D12) — C8 D17 cài thật (SupportCancellationRefunds)
package com.genie.order.order.application;

/**
 * Gọi trong transaction đổi trạng thái đơn, đúng một lần mỗi đơn. Bản mặc định ({@link OrderPorts}) chỉ báo nhân viên;
 * ký quỹ giữ {@code HELD} cho tới khi C8 hoàn.
 *
 * @see OrderPorts
 */
public interface CancellationRefunds {

    /** @param reason lý do hủy của shop ({@code OUT_OF_STOCK — ghi chú}) hoặc {@code DELIVERY_FAILED_RETURNED} */
    void refund(long orderId, String reason);
}
