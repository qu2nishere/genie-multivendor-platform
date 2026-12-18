package com.genie.promotion.flashsale.domain;

/**
 * Trạng thái một suất Flash Sale của người mua (ENTITY 4.10 — plan C6 D14, V30): {@code RESERVED} đơn chờ thanh toán,
 * {@code SOLD} đã trả tiền / COD, {@code RELEASED} phiên hết hạn / đơn bị hủy (suất trả lại chiến dịch).
 */
public enum FlashSalePurchaseStatus { RESERVED, SOLD, RELEASED }
