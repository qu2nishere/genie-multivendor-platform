package com.genie.promotion.flashsale.application;

/** Chiến dịch Flash Sale đổi trạng thái / bán — xóa cache công khai sau commit (plan C6 D18). */
public record FlashSaleChangedEvent(long campaignId) {
}
