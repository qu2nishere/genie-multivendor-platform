package com.genie.support.refund.domain;

/**
 * Enum AtFaultParty — bên có lỗi, chịu phí ship khi trả hàng ({@code refund_requests.at_fault_party}, V40; policy 11.4).
 * Khách không bao giờ có lỗi vì không có lý do trả hàng kiểu "đổi ý".
 */
public enum AtFaultParty {
    /** Shop: sai hàng, hàng giả, thiếu, lỗi, không đúng mô tả. */
    VENDOR,
    /** Hãng vận chuyển: vỡ khi vận chuyển, không nhận được hàng — sàn ứng trước rồi đòi hãng. */
    CARRIER;

    /** Phán quyết của sàn ghi đè lý do khách chọn. {@code outcome} {@code null} = không qua phân xử. */
    public static AtFaultParty of(RefundReasonCode reason, DisputeOutcome outcome) {
        if (outcome != null) {
            return outcome == DisputeOutcome.CARRIER_FAULT ? CARRIER : VENDOR;
        }
        return reason.carrierRelated() ? CARRIER : VENDOR;
    }
}
