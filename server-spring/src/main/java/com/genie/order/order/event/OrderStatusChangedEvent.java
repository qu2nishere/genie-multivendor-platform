package com.genie.order.order.event;

import java.time.OffsetDateTime;

public record OrderStatusChangedEvent(long orderId, String orderCode, long customerId, long vendorId,
                                      String previousStatus, String status, OffsetDateTime occurredAt) {
}
