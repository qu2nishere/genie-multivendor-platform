// Cổng hoàn tiền đơn online đã trả bị hủy (UC-ORD-10 b4; plan 2026-11-30 C5 Q10) — chuỗi C8 cài bản thật (UC-SUP-04)
package com.genie.order.order.application;

/**
 * Order khai, support (C8) cài: tạo {@code RefundRequest} hệ thống ({@code REFUND_ONLY}, {@code APPROVED}) cho toàn bộ đơn và
 * hoàn đúng nguồn. Gọi TRONG transaction hủy đơn. Bản mặc định ({@link OrderPorts}) chỉ báo Staff hoàn tay — ký quỹ giữ
 * {@code HELD} và không bị giải ngân vì đơn không bao giờ {@code COMPLETED}.
 */
public interface CancellationRefunds {

    /**
     * @param reasonCode {@code ORDER_CANCELLED} (khách / shop hủy), {@code DELIVERY_FAILED_RETURNED} (C4 — hoàn hàng về shop)
     */
    void refund(long orderId, String orderCode, String reasonCode);
}
