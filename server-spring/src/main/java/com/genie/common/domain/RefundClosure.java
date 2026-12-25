// Vì sao yêu cầu trả hàng bị đóng và ai đang nói (UC-SUP-01…03; API_SPEC 7.2; plan 2026-12-24 SL02)
package com.genie.common.domain;

import java.time.OffsetDateTime;

/**
 * Suy từ dữ liệu có sẵn của {@code refund_requests}, không thêm cột. Đặt ở {@code common} vì hai nơi cùng dựng khối
 * {@code refund_request} (đơn mua của {@code order}, danh sách trả hàng của {@code support}) và hai module không import nhau.
 */
public final class RefundClosure {

    static final int COMPLAINT_HOURS = 48;

    /** Chỉ có giá trị khi yêu cầu {@code REJECTED}. */
    public enum CloseReason {
        /** Sàn xem xét và bác khiếu nại. */
        PLATFORM_DENIED,
        /** Khách không bổ sung bằng chứng trong 48 giờ. */
        EVIDENCE_TIMEOUT,
        /** Shop từ chối, khách không khiếu nại trong 48 giờ. */
        COMPLAINT_TIMEOUT,
        /** Khách bấm chấp nhận shop từ chối. */
        ACCEPTED_REJECTION
    }

    /** Người viết lời nhắn kèm yêu cầu. */
    public enum Speaker { SHOP, PLATFORM }

    /** Lời nhắn hiện cho khách; hệ thống tự đóng thì không có ({@code from}, {@code text} đều {@code null}). */
    public record Message(Speaker from, String text) {

        static final Message NONE = new Message(null, null);

        public String fromName() {
            return from == null ? null : from.name();
        }
    }

    private RefundClosure() {
    }

    public static CloseReason reasonOf(String status, Long resolvedByStaffId, OffsetDateTime shopRejectedAt,
                                       OffsetDateTime resolvedAt) {
        if (!"REJECTED".equals(status)) {
            return null;
        }
        if (resolvedByStaffId != null) {
            return CloseReason.PLATFORM_DENIED;
        }
        if (shopRejectedAt == null) {
            return CloseReason.EVIDENCE_TIMEOUT;
        }
        boolean late = resolvedAt != null && !resolvedAt.isBefore(shopRejectedAt.plusHours(COMPLAINT_HOURS));
        return late ? CloseReason.COMPLAINT_TIMEOUT : CloseReason.ACCEPTED_REJECTION;
    }

    public static Message messageOf(String status, CloseReason closed, String evidenceRequestNote, String resolutionNote) {
        return switch (status) {
            case "AWAITING_EVIDENCE" -> of(Speaker.SHOP, evidenceRequestNote);
            case "SHOP_REJECTED" -> of(Speaker.SHOP, resolutionNote);
            case "REJECTED" -> closed == CloseReason.PLATFORM_DENIED ? of(Speaker.PLATFORM, resolutionNote)
                    : closed == CloseReason.ACCEPTED_REJECTION ? of(Speaker.SHOP, resolutionNote) : Message.NONE;
            default -> Message.NONE;
        };
    }

    private static Message of(Speaker from, String text) {
        return text == null || text.isBlank() ? Message.NONE : new Message(from, text);
    }

    public static String name(CloseReason r) {
        return r == null ? null : r.name();
    }
}
