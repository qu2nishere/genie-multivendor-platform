package com.genie.order.order.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

/** Các mốc bàn giao (policy 10.7; plan 2026-12-24 SL07.01, SL07.03). */
class HandoverPolicyTest {

    private static final OffsetDateTime T0 = OffsetDateTime.parse("2026-06-08T03:00:00Z");
    private final HandoverPolicy policy = new HandoverPolicy(Duration.ofHours(48), Duration.ofHours(24),
            Duration.ofDays(7), Duration.ofHours(24));

    @Test
    void deadlineFollowsConfirmationPreOrderAndPreparation() {
        assertThat(policy.dueAfterConfirm(T0, 0)).isEqualTo(T0.plusHours(48));
        assertThat(policy.dueAfterConfirm(T0, 1)).isEqualTo(T0.plusHours(48));
        assertThat(policy.dueAfterConfirm(T0, 10)).isEqualTo(T0.plusDays(10));
        assertThat(policy.dueAfterPrepare(T0.plusDays(10), T0)).isEqualTo(T0.plusDays(10));
        assertThat(policy.dueAfterPrepare(T0, T0.plusHours(1))).isEqualTo(T0.plusHours(25));
        assertThat(policy.dueAfterPrepare(null, T0)).isEqualTo(T0.plusHours(24));
        assertThat(policy.dueOf(null, T0)).isEqualTo(T0.plusHours(48));   // đơn cũ chưa ghi hạn
        assertThat(policy.dueOf(null, null)).isNull();
    }

    @Test
    void cancelsSevenDaysLateButNeverWithoutAFullDayOfWarning() {
        OffsetDateTime end = T0.plusDays(7);
        assertThat(policy.finalNoticeDue(T0, T0.plusDays(6).minusMinutes(1))).isFalse();
        assertThat(policy.finalNoticeDue(T0, T0.plusDays(6))).isTrue();
        assertThat(policy.cancelDue(T0, T0.plusDays(6), end.minusMinutes(1))).isFalse();
        assertThat(policy.cancelDue(T0, T0.plusDays(6), end)).isTrue();
        assertThat(policy.cancelDue(T0, null, T0.plusDays(60))).isFalse();                       // chưa báo ai thì không hủy
        assertThat(policy.cancelDue(T0, T0.plusDays(30), T0.plusDays(30).plusHours(23))).isFalse();
        assertThat(policy.cancelDue(T0, T0.plusDays(30), T0.plusDays(31))).isTrue();
        assertThat(policy.autoCancelAt(T0, null, T0.plusDays(1))).isEqualTo(end);
        assertThat(policy.autoCancelAt(T0, null, T0.plusDays(30))).isEqualTo(T0.plusDays(31));   // máy chủ ngừng lâu
    }

    @Test
    void viewOnlyExistsWhileTheShopStillHasToHandOver() {
        assertThat(policy.view("READY_FOR_PICKUP", T0, T0, null, T0)).isNull();
        assertThat(policy.view("PAID", null, null, null, T0)).isNull();
        assertThat(policy.view("PREPARING", T0, null, null, T0.minusSeconds(1)).overdue()).isFalse();
        assertThat(policy.view("PREPARING", T0, null, null, T0).overdue()).isTrue();
    }
}
