// Nút được phép trên đơn của người mua — một chỗ duy nhất giữ luật (API_SPEC 7.1 allowed_actions; plan 2026-11-30 C5 Q4, mục 3.2)
package com.genie.order.order.application;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Hàm thuần — web chỉ đọc {@code allowed_actions} server trả (bản mock của web chép đúng bảng này). Thứ tự phần tử theo thứ
 * tự nút trên giao diện. Mã: {@code PAY, CANCEL, TRACK, CHAT, CONFIRM_RECEIPT, REQUEST_RETURN, VIEW_RETURN, REVIEW,
 * BUY_AGAIN, REFUND_RETURNED} ({@code REFUND_RETURNED}: hàng hoàn về shop, khách hủy và nhận lại tiền — plan 2026-12-18).
 */
public final class OrderActions {

    /** Cửa sổ trả hàng / tự hoàn tất kể từ khi giao (UC-ORD-12, UC-SUP-01). */
    public static final Duration RETURN_WINDOW = Duration.ofDays(7);

    static final Set<String> RETURN_STATES = Set.of("RETURN_REQUESTED", "RETURN_APPROVED", "RETURN_REJECTED", "RETURNING",
            "RETURNED_TO_VENDOR", "PARTIALLY_REFUNDED");
    static final Set<String> CANCELLABLE_BEFORE_SHIPMENT = Set.of("PAID", "CONFIRMED", "PREPARING");
    static final Set<String> CLOSED = Set.of("REFUNDED", "CANCELLED", "CANCELLED_BY_VENDOR", "AUTO_CANCELLED");

    private OrderActions() {
    }

    /**
     * Trạng thái đơn cần cho luật.
     *
     * @param paymentMethod       {@code VNPAY / VIETQR / COD}
     * @param hasOutboundShipment đã có vận đơn chiều đi (không còn hủy được)
     * @param hasOpenRefund       có yêu cầu trả hàng chưa kết thúc
     * @param hasAnyRefund        từng có yêu cầu trả hàng (nút "Xem yêu cầu")
     */
    public record Facts(String status, String paymentMethod, OffsetDateTime deliveredAt, OffsetDateTime customerConfirmedAt,
                        boolean reviewed, boolean hasOutboundShipment, boolean hasOpenRefund, boolean hasAnyRefund) {

        boolean cod() {
            return "COD".equals(paymentMethod);
        }

        /** Đơn đã giao tới khách: online {@code DELIVERED}; COD {@code DELIVERED} hoặc {@code PAID} có {@code delivered_at}. */
        boolean delivered() {
            return "DELIVERED".equals(status) || ("PAID".equals(status) && cod() && deliveredAt != null);
        }

        /**
         * Đánh giá được: đơn hoàn tất, hoặc đã giao và khách tự xác nhận đã nhận (COD chờ đối soát vẫn còn {@code DELIVERED})
         * mà không có yêu cầu trả hàng đang mở — plan 2026-12-23 N06, bảng 3.6. Nút {@code REVIEW} và API đánh giá cùng hỏi
         * ở đây nên nút hiện ra thì bấm được.
         */
        boolean reviewable() {
            return "COMPLETED".equals(status) || (delivered() && customerConfirmedAt != null && !hasOpenRefund);
        }
    }

    public static boolean returnWindowOpen(OffsetDateTime deliveredAt, OffsetDateTime now) {
        return deliveredAt != null && now.isBefore(deliveredAt.plus(RETURN_WINDOW));
    }

    /** {@code return_window_closed} của API 7.2 — đã giao và quá 7 ngày. */
    public static boolean returnWindowClosed(OffsetDateTime deliveredAt, OffsetDateTime now) {
        return deliveredAt != null && !returnWindowOpen(deliveredAt, now);
    }

    public static List<String> of(Facts f, OffsetDateTime now) {
        List<String> out = new ArrayList<>(4);
        String s = f.status();
        if ("PENDING_PAYMENT".equals(s)) {
            if (f.cod()) {
                out.add("TRACK");
                out.add("CHAT");
                if (!f.hasOutboundShipment()) {
                    out.add("CANCEL");
                }
            } else {
                out.add("PAY");       // phiên hết hạn → cron UC-ORD-08 tự hủy trong vòng 1 phút; 6.12 trả GNE-INV-4093
                out.add("CANCEL");    // hủy theo phiên (API 6.13)
            }
            return out;
        }
        if (f.delivered()) {
            if (f.hasOpenRefund()) {
                return List.of("VIEW_RETURN", "TRACK", "CHAT");
            }
            if (f.customerConfirmedAt() == null) {
                out.add("CONFIRM_RECEIPT");
            } else if (f.reviewable() && !f.reviewed()) {
                out.add("REVIEW");
            }
            if (returnWindowOpen(f.deliveredAt(), now)) {
                out.add("REQUEST_RETURN");
            }
            out.add("TRACK");
            out.add("CHAT");
            return out;
        }
        if (CANCELLABLE_BEFORE_SHIPMENT.contains(s)) {   // PAID ở đây = online đã trả, chưa giao
            out.add("TRACK");
            out.add("CHAT");
            if (!f.hasOutboundShipment()) {
                out.add("CANCEL");
            }
            return out;
        }
        if ("READY_FOR_PICKUP".equals(s) || "DELIVERING".equals(s) || "DELIVERY_FAILED".equals(s)) {
            return List.of("TRACK", "CHAT");
        }
        if ("COMPLETED".equals(s)) {
            if (f.reviewable() && !f.reviewed()) {
                out.add("REVIEW");
            }
            out.add("BUY_AGAIN");
            out.add("CHAT");
            return out;
        }
        if ("RETURNED_AWAITING_ACTION".equals(s)) {   // hàng hoàn về shop, chờ shop giao lại — khách có thể dừng lại
            return List.of("REFUND_RETURNED", "TRACK", "CHAT");
        }
        if (RETURN_STATES.contains(s)) {
            if (f.hasAnyRefund()) {
                out.add("VIEW_RETURN");
            }
            if ("RETURNING".equals(s)) {
                out.add("TRACK");
            }
            out.add("CHAT");
            return out;
        }
        if (CLOSED.contains(s)) {
            return List.of("BUY_AGAIN", "CHAT");
        }
        return List.of("CHAT");
    }
}
