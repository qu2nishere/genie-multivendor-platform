package com.genie.payment.event;

/** Ký quỹ vừa được gỡ phong tỏa — khớp lại tiền ra đang lỗi của đơn sau commit (plan sửa sổ cái L02.04). */
public record EscrowUnfrozenEvent(long escrowId, long orderId) {
}
