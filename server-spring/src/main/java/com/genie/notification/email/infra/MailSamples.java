// Dữ liệu mẫu cho xem trước email (D11) và test render mọi mẫu (plan 2026-12-06 C11 J04.04, J04.05)
package com.genie.notification.email.infra;

import com.genie.common.mail.MailTemplate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Một bộ biến hợp lệ cho mỗi {@link MailTemplate} — cùng hình dạng listener thật gửi (chuỗi đã định dạng). Không có dữ liệu
 * thật của người dùng.
 */
public final class MailSamples {

    private static final String WEB = "http://localhost:4321";

    private MailSamples() {
    }

    public static Map<String, Object> of(MailTemplate template) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("name", "Nguyễn Văn An");
        switch (template) {
            case OTP -> {
                v.put("otp", "684468");
                v.put("expiresMinutes", 5L);
                v.put("action", "đăng nhập");
                v.put("purpose", "LOGIN");
            }
            case PASSWORD_CHANGED -> {
                v.put("email", "an.nguyen@example.com");
                v.put("method", "CHANGE");
                v.put("changedAt", "09:30 06/12/2026");
                v.put("device", "Chrome trên Windows");
                v.put("ip", "113.161.0.1");
            }
            case NEW_DEVICE_LOGIN -> {
                v.put("device", "Safari trên iPhone");
                v.put("ip", "113.161.0.1");
                v.put("loginAt", "09:30 06/12/2026");
            }
            case EMAIL_CHANGED -> {
                v.put("name", "Nguyễn Văn An");
                v.put("email", "an.nguyen@example.com");
                v.put("newEmail", "an****@example.com");
                v.put("changedAt", "09:30 06/12/2026");
                v.put("device", "Windows · Chrome 131");
                v.put("ip", "127.0.0.1");
            }
            case DELETION_SCHEDULED -> {
                v.put("email", "an.nguyen@example.com");
                v.put("requestedAt", "09:30 06/12/2026");
                v.put("anonymizeAt", "09:30 05/01/2027");
                v.put("graceDays", 30);
            }
            case KYC_APPROVED -> v.put("storeName", "TechZone");
            case KYC_REJECTED -> {
                v.put("storeName", "TechZone");
                v.put("reason", "Ảnh CCCD bị mờ, không đọc được số giấy tờ.");
                v.put("canRequestReview", true);
            }
            case KYC_SUPPLEMENT -> {
                v.put("storeName", "TechZone");
                v.put("documents", List.of("Giấy phép kinh doanh", "Ảnh mặt sau CCCD"));
                v.put("note", "Vui lòng chụp rõ 4 góc giấy tờ.");
                v.put("deadline", "23:59 13/12/2026");
            }
            case PAYOUT_ACCOUNT_CHANGED -> {
                v.put("storeName", "TechZone");
                v.put("action", "UPDATED");
                v.put("bankName", "Vietcombank");
                v.put("accountMasked", "0123 •••• 789");
                v.put("changedAt", "09:30 06/12/2026");
            }
            case STAFF_INVITATION -> {
                v.put("inviterName", "Quản trị viên");
                v.put("staffTitle", "Kiểm duyệt viên");
                v.put("activationUrl", WEB + "/auth/staff-activation?token=preview");
                v.put("expiresHours", 48);
            }
            case ACCOUNT_REACTIVATED -> {
                v.put("email", "an.nguyen@example.com");
                v.put("reason", "SUSPENSION_EXPIRED");
                v.put("reactivatedAt", "09:30 06/12/2026");
            }
            case PRODUCT_APPROVED, PRODUCT_REJECTED -> {
                v.put("storeName", "TechZone");
                v.put("productName", "Tai nghe Bluetooth Genie Pods");
                v.put("productId", 101);
                v.put("reason", "Ảnh sản phẩm có logo thương hiệu khác.");
            }
            case ORDER_PLACED -> {
                v.put("code", "TR-20261206-000101 +1");
                v.put("orderCodes", "TR-20261206-000101, TR-20261206-000102");
                v.put("paymentMethod", "VNPAY");
                v.put("paidOnline", true);
                v.put("placedAt", "09:30 06/12/2026");
                v.put("grandTotal", "1.190.750 ₫");
                v.put("orderUrl", WEB + "/account/orders");
                v.put("orders", List.of(
                        order("TR-20261206-000101", "TechZone", List.of(
                                item("Tai nghe Bluetooth Genie Pods", "Màu đen", 1, "590.000 ₫"),
                                item("Cáp sạc USB-C 1m", "", 2, "120.000 ₫")), "710.000 ₫", "30.000 ₫", "35.500 ₫",
                                "704.500 ₫"),
                        order("TR-20261206-000102", "Nhà Sách Mai", List.of(
                                item("Sổ tay Genie A5", "Bìa xanh", 3, "471.250 ₫")), "471.250 ₫", "15.000 ₫", "",
                                "486.250 ₫")));
            }
            case PAYMENT_FAILED -> {
                v.put("code", "TR123");
                v.put("amount", "1.190.750 ₫");
                v.put("method", "VNPAY");
                v.put("holdUntil", "09:45 06/12/2026");
                v.put("retryUrl", WEB + "/checkout/result?session=123");
            }
            case ORDER_CANCELLED -> {
                v.put("code", "TR-20261206-000101");
                v.put("cancelledBy", "SHOP");
                v.put("reason", "Shop tạm hết hàng phân loại bạn chọn.");
                v.put("refundAmount", "704.500 ₫");
                v.put("refundCoins", "5.000");
                v.put("voucherRestored", true);
                v.put("forShop", false);
                v.put("orderUrl", WEB + "/account/orders/101");
            }
            case ORDER_HANDOVER_LATE -> {
                v.put("code", "TR-20261206-000101");
                v.put("shopName", "TechZone");
                v.put("finalNotice", false);
                v.put("cancelAt", "09:30 15/12/2026");
                v.put("paidOnline", true);
                v.put("forShop", false);
                v.put("orderUrl", WEB + "/orders/101");
            }
            case NEW_ORDER_FOR_VENDOR -> {
                v.put("storeName", "TechZone");
                v.put("code", "TR-20261206-000101");
                v.put("total", "704.500 ₫");
                v.put("paymentMethod", "COD");
                v.put("confirmBy", "09:30 07/12/2026");
                v.put("items", List.of(item("Tai nghe Bluetooth Genie Pods", "Màu đen", 1, "590.000 ₫")));
                v.put("orderUrl", WEB + "/seller/orders");
            }
            case REFUND_REQUEST_NEW -> {
                v.put("storeName", "TechZone");
                v.put("code", "RR-000045");
                v.put("orderCode", "TR-20261206-000101");
                v.put("amount", "590.000 ₫");
                v.put("deadline", "09:30 08/12/2026");
                v.put("requestUrl", WEB + "/seller/returns");
            }
            case REFUND_REQUEST_UPDATE -> {
                v.put("code", "RR-000045");
                v.put("orderCode", "TR-20261206-000101");
                v.put("action", "EVIDENCE_REQUESTED");
                v.put("message", "Bạn gửi giúp shop video mở hộp nhé.");
                v.put("requestUrl", WEB + "/account/returns/45");
            }
            case DISPUTE_RESULT -> {
                v.put("code", "RR-000045");
                v.put("orderCode", "TR-20261206-000101");
                v.put("outcome", "REFUND_NOW");
                v.put("verdict", "Bằng chứng cho thấy sản phẩm lỗi do nhà sản xuất.");
                v.put("forShop", false);
                v.put("requestUrl", WEB + "/account/returns/45");
            }
            case REFUND_COMPLETED -> {
                v.put("code", "RR-000045");
                v.put("orderCode", "TR-20261206-000101");
                v.put("amount", "590.000 ₫");
                v.put("coins", "5.000");
                v.put("method", "VNPAY_API");
                v.put("transactionRef", "14567890");
                v.put("refundedAt", "10:15 09/12/2026");
                v.put("requestUrl", WEB + "/account/returns/45");
            }
            case WITHDRAWAL_APPROVED, WITHDRAWAL_REJECTED, WITHDRAWAL_COMPLETED -> {
                v.put("storeName", "TechZone");
                v.put("code", "PAYOUT-0088");
                v.put("amount", "5.000.000 ₫");
                v.put("bankName", "Vietcombank");
                v.put("accountMasked", "0123 •••• 789");
                v.put("reason", "Thông tin tài khoản nhận không khớp tên chủ shop.");
                v.put("bankReference", "FT26340123456");
                v.put("completedAt", "15:00 06/12/2026");
                v.put("walletUrl", WEB + "/seller/wallet");
            }
            case LOST_PARCEL_SHOP -> {
                v.put("storeName", "TechZone");
                v.put("code", "TR-20261206-000101");
                v.put("returnLeg", false);
                v.put("amount", "475.000 ₫");
                v.put("held", false);
                v.put("orderUrl", WEB + "/seller/orders");
            }
            default -> {
            }
        }
        return v;
    }

    private static Map<String, Object> order(String code, String shop, List<Map<String, Object>> items, String subtotal,
                                             String shipping, String discount, String total) {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("code", code);
        o.put("shopName", shop);
        o.put("items", items);
        o.put("subtotal", subtotal);
        o.put("shippingFee", shipping);
        o.put("discount", discount);
        o.put("total", total);
        return o;
    }

    private static Map<String, Object> item(String name, String variant, int quantity, String total) {
        Map<String, Object> i = new LinkedHashMap<>();
        i.put("name", name);
        i.put("variant", variant);
        i.put("quantity", quantity);
        i.put("total", total);
        return i;
    }
}
