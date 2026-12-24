// Hình dạng phản hồi của chuỗi trả hàng (API_SPEC 7.2 khối refund_request, 7.5–7.8, 10.4, 11.4; plan C8)
package com.genie.support.refund.application;

import java.time.OffsetDateTime;
import java.util.List;

/** JSON snake_case do {@code JacksonConfig}. */
public final class RefundViews {

    private RefundViews() {
    }

    // ===== khách (7.2 refund_request, 7.5, 7.6, D19) =====

    public record Buyer(long id, String code, long orderId, String status, String requestType, String reasonCode,
                        long refundAmount, String shopMessage, String messageFrom, String closeReason,
                        OffsetDateTime deadlineAt, String refundBankMasked, OffsetDateTime resolvedAt) {
    }

    public record BuyerDetail(long id, String code, long orderId, String orderCode, String status, String requestType,
                              String reasonCode, String note, long refundAmount, long shippingRefundAmount,
                              long coinRefundAmount, String shopMessage, String messageFrom, String closeReason,
                              OffsetDateTime deadlineAt,
                              String refundBankMasked, OffsetDateTime requestedAt, OffsetDateTime resolvedAt,
                              List<Item> items, List<Evidence> evidence, List<String> allowedActions) {
    }

    public record Item(long orderItemId, String productName, String variantName, int quantity, long amount,
                       String sku) {
    }

    /** Bằng chứng: link ký tạm 10 phút; {@code uploaded_by} ∈ {@code CUSTOMER, VENDOR}. */
    public record Evidence(String url, String mediaType, String name, String uploadedBy, int round) {
    }

    public record StatusOnly(long id, String status) {
    }

    /**
     * Phí ship shop phải chịu khi có lỗi (policy 11.4): {@code return_fee} chiều về, {@code outbound_fee} chiều đi (chỉ khi trả hết
     * đơn). {@code estimated = true} khi chưa hoàn xong. Shop chọn "hoàn tiền, không cần gửi lại" thì chỉ chịu
     * {@code outbound_fee}.
     */
    public record ShippingCharge(long returnFee, long outboundFee, long total, boolean estimated) {
    }

    // ===== shop (10.4) =====

    public record OrderRef(long id, String code) {
    }

    public record SellerItem(String productName, String variantName, String sku, int quantity) {
    }

    public record Seller(long id, String code, OrderRef order, String customerName, List<SellerItem> items,
                         String requestType, String reasonCode, List<Evidence> evidence, long refundAmount,
                         String status, OffsetDateTime deadlineAt, boolean evidenceRequested, String shopMessage,
                         String atFaultParty, ShippingCharge shippingCharge) {
    }

    // ===== Admin (11.4) =====

    public record AdminOrder(long id, String code, String paymentMethod) {
    }

    public record Party(long id, String name) {
    }

    public record Media(String type, String url) {
    }

    /** {@code refund_in_progress}: đơn có lệnh hoàn đang chạy → không phong tỏa được (policy 9.3, {@code 409 GNE-PAY-4095}). */
    public record EscrowRef(long id, String status, boolean refundInProgress) {
    }

    /**
     * {@code manual_transfer.to_account} là bản che để hiển thị; {@code account_number / bank_code / account_holder} là bản rõ
     * cho Staff {@code HANDLE_DISPUTE} dựng VietQR chuyển khoản (D9).
     */
    public record ManualTransfer(String toAccount, String transferContent, String bankCode, String accountNumber,
                                 String accountHolder, boolean awaitingCodRemittance) {
    }

    public record RefundBlock(long id, String gateway, String originalTransactionId, String gatewayRefundId,
                              long amount, String status, OffsetDateTime createdAt, ManualTransfer manualTransfer,
                              String failureReason) {
    }

    /** {@code status} ∈ {@code OPEN, AWAITING_RETURN, REFUNDED, DENIED}; {@code request_status} = trạng thái gốc. */
    public record Dispute(long id, String code, AdminOrder order, Party customer, Party shop, String reasonCode,
                          long amount, String status, String requestStatus, OffsetDateTime openedAt,
                          List<Media> customerEvidence, List<Media> shopEvidence, String refundAccount,
                          EscrowRef escrow, RefundBlock refund, String verdict, String outcome, boolean systemGenerated,
                          OffsetDateTime resolvedAt, List<String> suggestedActions, String atFaultParty,
                          ShippingCharge shippingCharge) {
    }
}
