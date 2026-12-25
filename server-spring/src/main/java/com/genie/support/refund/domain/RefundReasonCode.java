package com.genie.support.refund.domain;

import java.util.Set;

/**
 * Enum RefundReasonCode — lý do trả hàng (API_SPEC 16 "Trả hàng"; plan C8 D2). Lưu ở {@code refund_requests.reason}.
 * Ba mã cuối chỉ dùng cho yêu cầu hệ thống (D17), khách không chọn được.
 */
public enum RefundReasonCode {
    DAMAGED_IN_TRANSIT, WRONG_SIZE_COLOR, COUNTERFEIT, MISSING_ACCESSORIES, NOT_RECEIVED, NOT_AS_DESCRIBED, DEFECTIVE,
    ORDER_CANCELLED, DELIVERY_FAILED_RETURNED, CARRIER_LOST;

    /** Mã khách được chọn. */
    public static final Set<RefundReasonCode> CUSTOMER = Set.of(DAMAGED_IN_TRANSIT, WRONG_SIZE_COLOR, COUNTERFEIT,
            MISSING_ACCESSORIES, NOT_RECEIVED, NOT_AS_DESCRIBED, DEFECTIVE);

    /** Lỗi thường do hãng vận chuyển (policy 11.4) — sàn phải xác nhận trước khi ứng tiền hoàn. */
    public boolean carrierRelated() {
        return this == DAMAGED_IN_TRANSIT || this == NOT_RECEIVED;
    }

    /** Không cần ảnh + video (chỉ cần ghi chú) — D2. */
    public boolean evidenceOptional() {
        return this == NOT_RECEIVED;
    }
}
