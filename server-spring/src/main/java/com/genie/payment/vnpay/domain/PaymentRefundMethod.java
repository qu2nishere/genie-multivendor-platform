package com.genie.payment.vnpay.domain;

/**
 * Enum PaymentRefundMethod — cách hoàn tiền của một lệnh ({@code payment_refunds.method}, V32 — plan C8 D10, D11).
 */
public enum PaymentRefundMethod { VNPAY_API, MANUAL_TRANSFER }
