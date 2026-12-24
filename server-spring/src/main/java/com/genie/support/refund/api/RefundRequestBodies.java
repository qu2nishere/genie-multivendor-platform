// Thân request của chuỗi trả hàng (API_SPEC 7.5–7.8, 10.4, 11.4 — JSON snake_case; plan C8)
package com.genie.support.refund.api;

import java.util.List;

/** Dùng chung cho các controller của support. */
public final class RefundRequestBodies {

    private RefundRequestBodies() {
    }

    public record ItemBody(Long orderItemId, Integer quantity) {
    }

    /** {@code media_type} client gửi chỉ để hiển thị — server suy loại tệp từ khóa đã cấp. */
    public record EvidenceBody(String objectKey, String mediaType) {
    }

    public record BankBody(String bankCode, String accountNumber, String accountHolder) {
    }

    /** API 11.4: tài khoản của khách + kết quả tự kiểm trên cổng VNPay (chỉ cần khi server hỏi VNPay không ra). */
    public record SwitchToTransferBody(String bankCode, String accountNumber, String accountHolder, String gatewayCheck) {
    }

    /** API 7.5. */
    public record Create(Long orderId, String requestType, String reasonCode, String note, List<ItemBody> items,
                         List<EvidenceBody> evidence, BankBody refundBank) {
    }

    /** API 7.6 / shop gửi bằng chứng. */
    public record Evidence(List<EvidenceBody> evidence) {

        public List<String> keys() {
            return evidence == null ? List.of() : evidence.stream().map(EvidenceBody::objectKey).toList();
        }
    }

    public record Message(String message) {
    }

    public record Resolution(String resolution) {
    }

    public record Reason(String reason) {
    }

    public record Resolve(String outcome, String verdict) {
    }

    public record BankReference(String bankReference) {
    }
}
