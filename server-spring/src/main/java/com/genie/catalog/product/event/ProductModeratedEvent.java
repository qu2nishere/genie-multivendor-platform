// Sàn vừa ra quyết định với một sản phẩm — UC-CAT-13 bước 5–6, UC-CAT-11 bước 4 (plan C1 D14). Listener báo shop sau commit.
package com.genie.catalog.product.event;

/**
 * @param decision   {@code APPROVED} | {@code REJECTED} | {@code LOCKED} | {@code UNLOCKED}
 * @param reasonCode mã lý do từ chối / khóa (API 16 — {@code null} khi duyệt, mở khóa)
 * @param note       ghi chú thêm của Staff (NULLABLE)
 */
public record ProductModeratedEvent(long productId, long vendorUserId, String productName, String decision,
                                    String reasonCode, String note) {
}
