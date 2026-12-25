package com.genie.common.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.genie.common.domain.RefundClosure.CloseReason;
import com.genie.common.domain.RefundClosure.Message;
import com.genie.common.domain.RefundClosure.Speaker;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

/** Bốn đường đóng yêu cầu trả hàng và người nói (plan 2026-12-24 SL02.01). */
class RefundClosureTest {

    private static final OffsetDateTime REJECTED_AT = OffsetDateTime.parse("2026-06-08T07:00:00Z");

    @Test
    void tellsTheFourWaysARequestIsClosed() {
        assertThat(RefundClosure.reasonOf("REJECTED", 9L, REJECTED_AT, REJECTED_AT.plusHours(60)))
                .isEqualTo(CloseReason.PLATFORM_DENIED);
        assertThat(RefundClosure.reasonOf("REJECTED", null, null, REJECTED_AT)).isEqualTo(CloseReason.EVIDENCE_TIMEOUT);
        assertThat(RefundClosure.reasonOf("REJECTED", null, REJECTED_AT, REJECTED_AT.plusHours(48)))
                .isEqualTo(CloseReason.COMPLAINT_TIMEOUT);
        assertThat(RefundClosure.reasonOf("REJECTED", null, REJECTED_AT, REJECTED_AT.plusHours(48).minusSeconds(1)))
                .isEqualTo(CloseReason.ACCEPTED_REJECTION);
        assertThat(RefundClosure.reasonOf("RETURN_FAILED", null, null, REJECTED_AT)).isNull();
        assertThat(RefundClosure.reasonOf("REFUNDED", 9L, null, REJECTED_AT)).isNull();
    }

    @Test
    void neverPutsPlatformOrSystemWordsInTheShopsMouth() {
        assertThat(RefundClosure.messageOf("AWAITING_EVIDENCE", null, "Quay rõ lỗi", null))
                .isEqualTo(new Message(Speaker.SHOP, "Quay rõ lỗi"));
        assertThat(RefundClosure.messageOf("SHOP_REJECTED", null, null, "Hàng đúng mô tả").from()).isEqualTo(Speaker.SHOP);
        assertThat(RefundClosure.messageOf("REJECTED", CloseReason.PLATFORM_DENIED, null, "Không đủ căn cứ").from())
                .isEqualTo(Speaker.PLATFORM);
        assertThat(RefundClosure.messageOf("REJECTED", CloseReason.ACCEPTED_REJECTION, null, "Hàng đúng mô tả").from())
                .isEqualTo(Speaker.SHOP);
        for (CloseReason byClock : new CloseReason[] {CloseReason.EVIDENCE_TIMEOUT, CloseReason.COMPLAINT_TIMEOUT}) {
            assertThat(RefundClosure.messageOf("REJECTED", byClock, null, "Đóng: khách không…")).isEqualTo(Message.NONE);
        }
        assertThat(RefundClosure.messageOf("RETURN_FAILED", null, null, "Đóng: quá hạn")).isEqualTo(Message.NONE);
    }
}
