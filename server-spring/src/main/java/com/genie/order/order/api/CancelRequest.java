package com.genie.order.order.api;

/**
 * Thân yêu cầu hủy đơn / hủy nhóm đơn — API 7.3, 6.13: {@code {reason_code, note}} (mã API_SPEC 16.4; kiểm ở
 * {@code CustomerCancelReason}) — plan 2026-11-30 C5 Q6.
 */
public record CancelRequest(String reasonCode, String note) {
}
