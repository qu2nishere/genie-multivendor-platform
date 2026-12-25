package com.genie.common.mail;

import java.util.Locale;
import java.util.Map;

/**
 * Mẫu email (Thymeleaf, {@code resources/templates/email/<file>.html}) và tiêu đề theo ngôn ngữ.
 * Biến dùng chung mọi mẫu: {@code lang} ({@code vi} / {@code en}), {@code appName}, {@code webUrl}.
 * <p>
 * Email giao dịch (plan 2026-12-06 C11 D7) dùng layout chung {@code email/layout/base.html}; tiêu đề có thể chứa
 * {@code {code}} — thay bằng biến {@code code} (mã đơn / mã yêu cầu). {@code notificationType} = giá trị cột
 * {@code notifications.type} của dòng outbox (loại gần nhất — mẫu thật ở {@code template_key}); {@code once} = mỗi người
 * nhận chỉ nhận một lần cho cùng đối tượng (chống gửi trùng — D10).
 */
public enum MailTemplate {

    /** Biến: {@code otp}, {@code expiresMinutes}, {@code purpose} (mã OtpPurpose). */
    OTP("otp", "Mã xác thực Genie", "Your Genie verification code"),
    /** Biến: {@code changedAt}. */
    PASSWORD_CHANGED("password-changed", "Mật khẩu Genie Shop của bạn vừa được thay đổi", "Your Genie Shop password was changed"),
    /** Biến: {@code device}, {@code ip}, {@code loginAt}. */
    NEW_DEVICE_LOGIN("new-device", "Đăng nhập Genie từ thiết bị mới", "New sign-in to your Genie account"),
    /** Biến: {@code newEmail}. */
    EMAIL_CHANGED("email-changed", "Email đăng nhập Genie đã thay đổi", "Your Genie sign-in email was changed"),
    /** Biến: {@code anonymizeAt}. */
    DELETION_SCHEDULED("deletion-scheduled", "Genie Shop đã nhận yêu cầu xóa tài khoản của bạn", "We received your Genie Shop account deletion request"),
    /** KYC đã duyệt (UC-VND-03/04). Biến: {@code name}, {@code storeName}. */
    KYC_APPROVED("kyc-approved", "Hồ sơ xác minh của shop đã được duyệt", "Your shop has been verified"),
    /** KYC bị từ chối. Biến: {@code name}, {@code storeName}, {@code reason}, {@code canRequestReview}. */
    KYC_REJECTED("kyc-rejected", "Hồ sơ xác minh của shop chưa được duyệt", "Your shop documents were not approved"),
    /** Yêu cầu bổ sung KYC. Biến: {@code name}, {@code storeName}, {@code documents}, {@code note}, {@code deadline}. */
    KYC_SUPPLEMENT("kyc-supplement", "Hồ sơ xác minh cần bổ sung giấy tờ", "Your shop needs more documents to be verified"),
    /** Đổi / xóa tài khoản nhận tiền (UC-VND-07). Biến: {@code name}, {@code storeName}, {@code action}, {@code bankName}, {@code accountMasked}, {@code changedAt}. */
    PAYOUT_ACCOUNT_CHANGED("payout-account-changed", "Tài khoản nhận tiền của shop vừa thay đổi", "Your shop payout account was changed"),
    /** Mời nhân viên kích hoạt tài khoản (UC-ADM-01, plan B1 R01.03). Biến: {@code name}, {@code inviterName}, {@code staffTitle}, {@code activationUrl}, {@code expiresHours}. */
    STAFF_INVITATION("staff-invitation", "Lời mời tham gia quản trị Genie Shop", "You are invited to Genie Shop admin"),
    /** Tài khoản được mở lại (UC-ADM-03, plan 2026-11-24 D2). Biến: {@code name}, {@code email}, {@code reason} ({@code SUSPENSION_EXPIRED} | {@code ADMIN}), {@code reactivatedAt}. */
    ACCOUNT_REACTIVATED("account-reactivated", "Tài khoản Genie Shop của bạn đã được mở lại", "Your Genie Shop account has been reactivated"),
    /** Sản phẩm được duyệt (UC-CAT-13 bước 5; plan C1 D14). Biến: {@code name}, {@code storeName}, {@code productName}, {@code productId}. */
    PRODUCT_APPROVED("product-approved", "Sản phẩm của bạn đã được duyệt", "Your product has been approved"),
    /** Sản phẩm bị từ chối / sàn khóa (UC-CAT-11, 13). Biến: {@code name}, {@code storeName}, {@code productName}, {@code productId}, {@code reason}. */
    PRODUCT_REJECTED("product-rejected", "Sản phẩm của bạn chưa được duyệt", "Your product was not approved"),

    // ===== Email giao dịch (UC-NOT-03; plan 2026-12-06 C11 D7) — biến chung: name, code, orderUrl… xem từng mẫu =====

    /** Đặt hàng / thanh toán thành công (hóa đơn điện tử). Biến: {@code name, code (mã đơn đầu, "+N" khi nhiều shop), orderCodes, paymentMethod, paidOnline, orders[{code, shopName, items[{name, variant, quantity, price, total}], subtotal, shippingFee, discount, total}], grandTotal, placedAt, orderUrl}. */
    ORDER_PLACED("order-confirmed", "Genie Shop đã nhận đơn hàng {code}", "We received your Genie Shop order {code}",
            "ORDER_STATUS_CHANGED", true),
    /** Thanh toán online thất bại. Biến: {@code name, code (mã giao dịch), amount, method, holdUntil, retryUrl}. */
    PAYMENT_FAILED("payment-failed", "Thanh toán chưa thành công", "Your payment did not go through", "PAYMENT_FAILED",
            false),
    /** Đơn bị hủy / shop từ chối / tự hủy quá hạn. Biến: {@code name, code, cancelledBy (SHOP|SHOP_LATE|CUSTOMER|SYSTEM), reason, refundAmount, refundCoins, voucherRestored, forShop, orderUrl}. */
    ORDER_CANCELLED("order-cancelled", "Đơn hàng {code} đã bị hủy", "Order {code} has been cancelled",
            "ORDER_STATUS_CHANGED", true),
    /** Shop trễ hạn bàn giao kiện hàng (policy 10.7). Biến: {@code name, code, shopName, finalNotice, cancelAt, paidOnline, forShop, orderUrl}. */
    ORDER_HANDOVER_LATE("order-handover-late", "Đơn hàng {code} giao trễ", "Order {code} is running late",
            "ORDER_STATUS_CHANGED", false),   // hai lượt: nhắc và cảnh báo cuối
    /** Shop có đơn mới cần xác nhận. Biến: {@code name, storeName, code, total, paymentMethod, confirmBy, items[…], orderUrl}. */
    NEW_ORDER_FOR_VENDOR("new-order-vendor", "Đơn hàng mới {code} cần xác nhận", "New order {code} awaiting confirmation",
            "NEW_ORDER_FOR_VENDOR", true),
    /** Shop nhận yêu cầu trả hàng mới. Biến: {@code name, storeName, code (mã yêu cầu), orderCode, amount, deadline, requestUrl}. */
    REFUND_REQUEST_NEW("refund-request-new", "Yêu cầu trả hàng mới {code}", "New return request {code}",
            "ORDER_STATUS_CHANGED", true),
    /** Shop xử lý yêu cầu trả hàng. Biến: {@code name, code, orderCode, action (EVIDENCE_REQUESTED|APPROVED|REJECTED|RETURN_RECEIVED|CLOSED), message, requestUrl}. */
    REFUND_REQUEST_UPDATE("refund-request-update", "Cập nhật yêu cầu trả hàng {code}", "Update on return request {code}",
            "ORDER_STATUS_CHANGED", false),
    /** Sàn phân xử khiếu nại. Biến: {@code name, code, orderCode, outcome (REFUND_NOW|RETURN_THEN_REFUND|DENY|CARRIER_FAULT), verdict, forShop, requestUrl}. */
    DISPUTE_RESULT("dispute-result", "Kết quả phân xử yêu cầu {code}", "Dispute decision for request {code}",
            "ORDER_STATUS_CHANGED", false),
    /** Đã hoàn tiền. Biến: {@code name, code, orderCode, amount, coins, method (VNPAY_API|MANUAL_TRANSFER), transactionRef, refundedAt, requestUrl}. */
    REFUND_COMPLETED("refund", "Genie Shop đã hoàn tiền cho yêu cầu {code}", "Your refund for request {code} is complete",
            "REFUND_PROCESSED", true),
    /** Lệnh rút được duyệt. Biến: {@code name, storeName, code (PAYOUT-…), amount, bankName, accountMasked, walletUrl} — gửi từ C9 {@code WithdrawalNotifier}. */
    WITHDRAWAL_APPROVED("withdrawal-approved", "Lệnh rút tiền {code} đã được duyệt", "Withdrawal {code} approved",
            "SYSTEM_ALERT", true),
    /** Lệnh rút bị từ chối. Biến: {@code name, storeName, code, amount, reason, walletUrl}. */
    WITHDRAWAL_REJECTED("withdrawal-rejected", "Lệnh rút tiền {code} bị từ chối", "Withdrawal {code} rejected",
            "SYSTEM_ALERT", true),
    /** Lệnh rút đã chuyển xong. Biến: {@code name, storeName, code, amount, bankName, accountMasked, bankReference, completedAt, walletUrl}. */
    WITHDRAWAL_COMPLETED("withdrawal-completed", "Lệnh rút tiền {code} đã hoàn tất", "Withdrawal {code} completed",
            "SYSTEM_ALERT", true),
    /** Sàn xác nhận hãng làm mất kiện (policy 10.6). Biến: {@code name, storeName, code (mã đơn), returnLeg, amount (tiền shop nhận của đơn), held (ký quỹ còn bị giữ), orderUrl}. */
    LOST_PARCEL_SHOP("lost-parcel-shop", "Đơn hàng {code} bị đơn vị vận chuyển làm mất — shop vẫn nhận tiền",
            "Order {code} was lost by the carrier — you still get paid", "ORDER_STATUS_CHANGED", true);

    private final String file;
    private final String subjectVi;
    private final String subjectEn;
    private final String notificationType;
    private final boolean once;

    MailTemplate(String file, String subjectVi, String subjectEn) {
        this(file, subjectVi, subjectEn, "SYSTEM_ALERT", false);
    }

    MailTemplate(String file, String subjectVi, String subjectEn, String notificationType, boolean once) {
        this.file = file;
        this.subjectVi = subjectVi;
        this.subjectEn = subjectEn;
        this.notificationType = notificationType;
        this.once = once;
    }

    /** Giá trị {@code notifications.type} cho dòng outbox của mẫu này (CHECK V10 / V33 — không thêm giá trị mới). */
    public String notificationType() {
        return switch (this) {
            case KYC_APPROVED -> "KYC_APPROVED";
            case KYC_REJECTED -> "KYC_REJECTED";
            case NEW_DEVICE_LOGIN -> "NEW_DEVICE_LOGIN";
            case PRODUCT_APPROVED -> "PRODUCT_APPROVED";
            case PRODUCT_REJECTED -> "PRODUCT_REJECTED";
            default -> notificationType;
        };
    }

    /** Mỗi người nhận chỉ nhận một lần cho cùng đối tượng (D10). */
    public boolean once() {
        return once;
    }

    /** Tên mẫu cho Thymeleaf, ví dụ {@code email/otp}. */
    public String templateName() {
        return "email/" + file;
    }

    public String subject(Locale locale) {
        return locale != null && "en".equals(locale.getLanguage()) ? subjectEn : subjectVi;
    }

    /** Tiêu đề có {@code {code}} thay bằng biến {@code code} (thiếu biến → bỏ chỗ trống). */
    public String subject(Locale locale, Map<String, Object> variables) {
        String s = subject(locale);
        if (!s.contains("{code}")) {
            return s;
        }
        Object code = variables == null ? null : variables.get("code");
        return code == null ? s.replace(" {code}", "").replace("{code}", "") : s.replace("{code}", code.toString());
    }
}
