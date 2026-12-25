package com.genie.payment.sepay.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Đếm số lần lỗi và tách lý do từ {@code bank_transactions.note} (plan sửa sổ cái L02.03, L02.06). */
class BankRematchNotesTest {

    @Test
    void countsFailedAttemptsFromTheNote() {
        assertThat(SepayWebhookService.failedAttempts(null)).isZero();
        assertThat(SepayWebhookService.failedAttempts("AMOUNT_MISMATCH: cần 1, chuyển 2")).isZero();
        assertThat(SepayWebhookService.failedAttempts("ERROR: IllegalStateException")).isEqualTo(1);   // dữ liệu cũ
        assertThat(SepayWebhookService.failedAttempts("ERROR: IllegalStateException #3")).isEqualTo(3);
    }

    @Test
    void extractsTheReasonCode() {
        assertThat(BankRematchService.reason("ERROR: IllegalStateException #2")).isEqualTo("ERROR");
        assertThat(BankRematchService.reason("AMOUNT_MISMATCH: cần 1, chuyển 2")).isEqualTo("AMOUNT_MISMATCH");
        assertThat(BankRematchService.reason("NO_MATCHER_FOR_TRDP")).isEqualTo("NO_MATCHER");
        assertThat(BankRematchService.reason("NO_CODE")).isEqualTo("NO_CODE");
        assertThat(BankRematchService.reason(null)).isNull();
    }
}
