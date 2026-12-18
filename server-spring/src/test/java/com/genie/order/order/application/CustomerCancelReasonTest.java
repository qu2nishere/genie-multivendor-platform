package com.genie.order.order.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.genie.common.error.InvalidRequestException;
import org.junit.jupiter.api.Test;

/** Lý do hủy của khách — API_SPEC 16.4 (plan 2026-11-30 C5 Q6). */
class CustomerCancelReasonTest {

    @Test
    void validReasons() {
        assertThat(CustomerCancelReason.validate("CHANGE_OF_MIND", null)).isNull();
        assertThat(CustomerCancelReason.validate("FOUND_BETTER_PRICE", "  rẻ hơn  ")).isEqualTo("rẻ hơn");
        assertThat(CustomerCancelReason.validate("OTHER", "Đặt nhầm")).isEqualTo("Đặt nhầm");
    }

    @Test
    void invalidReasonsAreRejected() {
        assertThatThrownBy(() -> CustomerCancelReason.validate(null, null)).isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> CustomerCancelReason.validate("CHANGE_MIND", null))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> CustomerCancelReason.validate("OTHER", "  ")).isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> CustomerCancelReason.validate("OTHER", "x".repeat(501)))
                .isInstanceOf(InvalidRequestException.class);
    }
}
