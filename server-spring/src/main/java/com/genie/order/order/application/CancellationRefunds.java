// Cổng hoàn tiền đơn online đã trả bị hủy (UC-ORD-10 b4; plan 2026-11-30 C5 Q10) — chuỗi C8 cài bản thật (UC-SUP-04)
package com.genie.order.order.application;

/**
 * Order khai, support (C8) cài: tạo {@code RefundRequest} hệ thống ({@code REFUND_ONLY}, {@code APPROVED}) cho toàn bộ đơn và
 * hoàn đúng nguồn. Gọi TRONG transaction hủy đơn. Bản mặc định ({@link OrderPorts}) chỉ báo Staff hoàn tay — ký quỹ giữ
 * {@code HELD} và không bị giải ngân vì đơn không bao giờ {@code COMPLETED}.
 */
public interface CancellationRefunds {

    /** Vì sao hoàn — lưu tên vào {@code refund_requests.reason}; payment dựa vào đây để ghi phí ship (policy 10.3). */
    enum Cause {
        /** Khách / shop hủy khi chưa bàn giao cho hãng — chưa phát sinh ship. */
        ORDER_CANCELLED,
        /** Giao thất bại, hàng đã về shop, không giao lại (C4) — đã phát sinh ship đi và về. */
        DELIVERY_FAILED_RETURNED
    }

    void refund(long orderId, String orderCode, Cause cause);
}
