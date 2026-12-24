package com.genie.order.order.event;

import java.time.OffsetDateTime;

/**
 * Shop trễ hạn bàn giao kiện hàng (policy 10.7) — phát trong transaction của lượt nhắc.
 *
 * @param finalNotice lượt cảnh báo cuối, 24 giờ trước khi tự hủy
 * @param cancelAt    lúc đơn tự hủy nếu vẫn chưa bàn giao
 */
public record HandoverOverdueEvent(long orderId, boolean finalNotice, OffsetDateTime cancelAt) {
}
