// Hạn shop bàn giao kiện hàng và mốc tự hủy (policy 10.7; UC-LOG-01, UC-LOG-16; plan 2026-12-24 SL07)
package com.genie.order.order.application;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Một nơi tính mọi mốc: hạn bàn giao H, lượt nhắc (H), cảnh báo cuối (H + 7 ngày − 24 giờ), tự hủy (H + 7 ngày và cảnh báo
 * cuối đã gửi đủ 24 giờ). Trang của khách, của shop và tác vụ chạy nền cùng hỏi ở đây.
 */
@Component
public class HandoverPolicy {

    /** Đơn đang chờ shop bàn giao. */
    static final Set<String> WAITING = Set.of("CONFIRMED", "PREPARING");

    private final Duration window;
    private final Duration afterPrepare;
    private final Duration cancelAfter;
    private final Duration finalNotice;

    public HandoverPolicy(@Value("${genie.order.handover-window:PT48H}") Duration window,
                          @Value("${genie.order.handover-after-prepare:PT24H}") Duration afterPrepare,
                          @Value("${genie.order.handover-cancel-after:P7D}") Duration cancelAfter,
                          @Value("${genie.order.handover-final-notice:PT24H}") Duration finalNotice) {
        this.window = window;
        this.afterPrepare = afterPrepare;
        this.cancelAfter = cancelAfter;
        this.finalNotice = finalNotice;
    }

    /** {@code overdue}: đã quá hạn; {@code autoCancelAt}: sớm nhất hệ thống tự hủy. */
    public record Handover(OffsetDateTime dueAt, boolean overdue, OffsetDateTime autoCancelAt) {
    }

    public Duration window() {
        return window;
    }

    public Duration cancelAfter() {
        return cancelAfter;
    }

    public Duration finalNotice() {
        return finalNotice;
    }

    /** Hạn khi vừa xác nhận; hàng đặt trước không sớm hơn số ngày chuẩn bị dài nhất trong đơn. */
    OffsetDateTime dueAfterConfirm(OffsetDateTime confirmedAt, int preOrderDays) {
        return later(confirmedAt.plus(window), confirmedAt.plusDays(preOrderDays));
    }

    /** Hạn khi shop bấm chuẩn bị: không bao giờ sớm hơn hạn đã báo trước đó. */
    OffsetDateTime dueAfterPrepare(OffsetDateTime previous, OffsetDateTime now) {
        return later(previous, now.plus(afterPrepare));
    }

    /** Đơn xác nhận trước khi có mốc này chưa ghi hạn → tính từ lúc xác nhận. */
    OffsetDateTime dueOf(OffsetDateTime expectedAt, OffsetDateTime confirmedAt) {
        return expectedAt != null || confirmedAt == null ? expectedAt : confirmedAt.plus(window);
    }

    boolean finalNoticeDue(OffsetDateTime due, OffsetDateTime now) {
        return !now.isBefore(due.plus(cancelAfter).minus(finalNotice));
    }

    boolean cancelDue(OffsetDateTime due, OffsetDateTime finalNoticeAt, OffsetDateTime now) {
        return finalNoticeAt != null && !now.isBefore(autoCancelAt(due, finalNoticeAt, now));
    }

    /** Cảnh báo cuối gửi muộn (máy chủ ngừng lâu, đơn cũ) thì mốc hủy lùi theo. */
    OffsetDateTime autoCancelAt(OffsetDateTime due, OffsetDateTime finalNoticeAt, OffsetDateTime now) {
        OffsetDateTime planned = due.plus(cancelAfter);
        if (finalNoticeAt == null && !finalNoticeDue(due, now)) {
            return planned;
        }
        return later(planned, (finalNoticeAt == null ? now : finalNoticeAt).plus(finalNotice));
    }

    /** Khối {@code handover} của API; đơn không còn chờ bàn giao → {@code null}. */
    public Handover view(String status, OffsetDateTime expectedAt, OffsetDateTime confirmedAt, OffsetDateTime finalNoticeAt,
                         OffsetDateTime now) {
        OffsetDateTime due = WAITING.contains(status) ? dueOf(expectedAt, confirmedAt) : null;
        return due == null ? null : new Handover(due, !now.isBefore(due), autoCancelAt(due, finalNoticeAt, now));
    }

    private static OffsetDateTime later(OffsetDateTime a, OffsetDateTime b) {
        return a != null && a.isAfter(b) ? a : b;
    }
}
