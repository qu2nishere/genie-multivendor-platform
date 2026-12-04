package com.genie.order.checkout.domain;

/**
 * Enum SessionStatus — ENTITY.md Phụ lục A. ← CheckoutSession.status
 */
public enum SessionStatus { INITIATED, PAYMENT_PENDING, COMPLETED, FAILED, EXPIRED, CANCELLED } // ← CheckoutSession.status (CANCELLED: khách hủy nhóm đơn — plan C5 Q8)
