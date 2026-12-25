// Câu chữ của mã lý do hủy đơn dùng trong thông báo và email (API_SPEC 16.4) — người dùng không bao giờ thấy mã
package com.genie.order.order.application;

import java.util.Map;

final class CancelReasonLabels {

    private static final Map<String, String> LABELS = Map.ofEntries(
            Map.entry("CHANGE_OF_MIND", "Đổi ý, không muốn mua nữa"),
            Map.entry("CHANGE_ADDRESS", "Muốn đổi địa chỉ"),
            Map.entry("CHANGE_VARIANT", "Muốn đổi sản phẩm / phân loại"),
            Map.entry("FOUND_BETTER_PRICE", "Tìm được giá tốt hơn"),
            Map.entry("OUT_OF_STOCK", "Shop hết hàng thực tế"),
            Map.entry("WRONG_PRICE", "Sai giá niêm yết"),
            Map.entry("CANNOT_DELIVER_AREA", "Không giao tới khu vực của bạn"),
            Map.entry("PAYMENT_TIMEOUT", "Quá hạn thanh toán"),
            Map.entry("HANDOVER_TIMEOUT", "Shop không giao hàng đúng hạn"),
            Map.entry("CARRIER_LOST", "Đơn vị vận chuyển làm thất lạc hàng"));

    private CancelReasonLabels() {
    }

    /** {@code null} khi không có câu riêng ({@code OTHER}, mã lạ) — người gọi dùng ghi chú. */
    static String of(String code) {
        return code == null ? null : LABELS.get(code);
    }

    /** Lý do đủ để đọc: nhãn, kèm ghi chú nếu có; không có gì → {@code "Lý do khác"}. */
    static String describe(String code, String note) {
        String label = of(code);
        boolean noted = note != null && !note.isBlank();
        if (label == null) {
            return noted ? note : "Lý do khác";
        }
        return noted ? label + ": " + note : label;
    }
}
