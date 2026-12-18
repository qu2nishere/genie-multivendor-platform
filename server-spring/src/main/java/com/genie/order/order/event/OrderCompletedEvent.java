package com.genie.order.order.event;

import java.time.OffsetDateTime;

/**
 * Đơn con vừa {@code COMPLETED} (UC-ORD-11 khách xác nhận, UC-ORD-12 tự hoàn tất / hoàn tất sau đối soát COD) — mở nút
 * "Đánh giá" (C7), thống kê (C10). Phát trong transaction hoàn tất.
 *
 * @param trigger         {@code BUYER_CONFIRMED / AUTO_COMPLETE_7D / COD_REMITTED}
 * @param escrowReleased  ký quỹ đã giải ngân cho shop ngay trong cùng transaction
 */
public record OrderCompletedEvent(long orderId, String orderCode, long customerId, long vendorUserId,
                                  OffsetDateTime completedAt, String trigger, boolean escrowReleased) {
}
