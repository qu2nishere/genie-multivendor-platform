package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import org.junit.jupiter.api.Test;

/** Hạn chót 48 giờ / 7 ngày (plan C8 D8, N5, U04.05). */
class RefundDeadlineJobIT extends RefundTestSupport {

    @Test
    void fourDeadlinesMoveRequestsOrdersAndEscrowsLikeEntity81() throws Exception {
        One silent = deliveredOrder("VNPAY", 40_000, 1);
        long silentId = openRefund(silent, "REFUND_ONLY", 1);

        One noEvidence = deliveredOrder("VNPAY", 41_000, 1);
        long noEvidenceId = openRefund(noEvidence, "REFUND_ONLY", 1);
        seller(noEvidence.vendor(), noEvidenceId, "request-evidence", "{\"message\":\"Thêm video\"}")
                .andExpect(status().isOk());

        One rejected = deliveredOrder("VNPAY", 42_000, 1);
        long rejectedId = openRefund(rejected, "REFUND_ONLY", 1);
        seller(rejected.vendor(), rejectedId, "reject", "{\"reason\":\"Không lỗi\"}").andExpect(status().isOk());

        One notShipped = deliveredOrder("VNPAY", 43_000, 1);
        long notShippedId = openRefund(notShipped, "RETURN_AND_REFUND", 1);
        seller(notShipped.vendor(), notShippedId, "approve", "{\"resolution\":\"APPROVE_WITH_RETURN\"}")
                .andExpect(status().isOk());

        clock.advance(Duration.ofHours(49));
        var first = deadlines.run();
        assertThat(first.autoApproved()).isGreaterThanOrEqualTo(1);

        assertThat(rrStatus(silentId)).isEqualTo("REFUNDED");   // REFUND_ONLY → hoàn ngay sau commit
        assertThat(orderStatus(silent.orderId())).isEqualTo("REFUNDED");

        assertThat(rrStatus(noEvidenceId)).isEqualTo("REJECTED");
        assertThat(orderStatus(noEvidence.orderId())).isEqualTo("COMPLETED");
        assertThat(escrowStatus(noEvidence.orderId())).isEqualTo("HELD");
        assertClosure(noEvidence, noEvidenceId, "EVIDENCE_TIMEOUT", null, null);

        assertThat(rrStatus(rejectedId)).isEqualTo("REJECTED");
        assertThat(orderStatus(rejected.orderId())).isEqualTo("COMPLETED");
        assertClosure(rejected, rejectedId, "COMPLAINT_TIMEOUT", null, null);

        assertThat(rrStatus(notShippedId)).isEqualTo("AWAITING_RETURN_SHIPMENT");
        clock.advance(Duration.ofDays(6));
        deadlines.run();
        assertThat(rrStatus(notShippedId)).isEqualTo("RETURN_FAILED");
        assertThat(orderStatus(notShipped.orderId())).isEqualTo("COMPLETED");   // RETURN_APPROVED → COMPLETED
        assertThat(escrowStatus(notShipped.orderId())).isEqualTo("HELD");
        assertClosure(notShipped, notShippedId, null, null, null);

        // chạy lại không đổi gì thêm
        var again = deadlines.run();
        assertThat(rrStatus(silentId)).isEqualTo("REFUNDED");
        assertThat(again.returnFailed()).isZero();
    }
}
