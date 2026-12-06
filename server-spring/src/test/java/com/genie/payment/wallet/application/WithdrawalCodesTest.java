package com.genie.payment.wallet.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.genie.payment.sepay.application.ContentCodeParser;
import com.genie.payment.wallet.domain.WithdrawalRequest;
import com.genie.payment.wallet.domain.WithdrawalStatus;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;

/** Mã lệnh rút, khối chuyển khoản, luật chuyển trạng thái (plan C9 D8, D9). */
class WithdrawalCodesTest {

    @Test
    void codesArePaddedAndParsableBySepay() {
        assertThat(WithdrawalCodes.code(12)).isEqualTo("PAYOUT-0012");
        assertThat(WithdrawalCodes.code(123456)).isEqualTo("PAYOUT-123456");
        assertThat(WithdrawalCodes.transferContent(12)).isEqualTo("TRWD0012");
        var parsed = ContentCodeParser.parse("MBVCB.123 GENIE CHI TRWD0012 FT", null).orElseThrow();
        assertThat(parsed.prefix()).isEqualTo(ContentCodeParser.WITHDRAWAL);
        assertThat(parsed.id()).isEqualTo(12L);
        assertThat(WithdrawalCodes.bankMasked("Vietcombank", "0071000006712")).isEqualTo("Vietcombank ••6712");
        assertThat(SellerWalletQuery.maskAccount("0071000006712")).isEqualTo("•••• •••• 6712");
        assertThat(SellerWalletQuery.csvFileName(YearMonth.of(2026, 6))).isEqualTo("so-giao-dich-vi-06-2026.csv");
    }

    @Test
    void transferBlockCarriesFullAccountAndSepayQrImage() {
        WithdrawalRequest r = WithdrawalRequest.builder().id(12L).walletId(1L).amount(new BigDecimal("5000000.00"))
                .bankName("MB Bank").bankAccountNumber("0071000006712").bankAccountName("DANG QUOC HUY")
                .status(WithdrawalStatus.APPROVED).requestedAt(OffsetDateTime.parse("2026-06-08T09:00:00+07:00")).build();
        WithdrawalService.Transfer t = WithdrawalService.transferOf(r);
        assertThat(t.accountNumber()).isEqualTo("0071000006712");
        assertThat(t.amount()).isEqualTo(5_000_000L);
        assertThat(t.transferContent()).isEqualTo("TRWD0012");
        assertThat(t.qrImageUrl()).isEqualTo("https://qr.sepay.vn/img?acc=0071000006712&bank=MBBank&amount=5000000&des=TRWD0012");
    }

    @Test
    void statusMachineAllowsOnlyTheTlcnSteps() {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-08T09:00:00+07:00");
        WithdrawalRequest r = WithdrawalRequest.builder().id(1L).walletId(1L).amount(BigDecimal.TEN).bankName("B")
                .bankAccountNumber("1").bankAccountName("A").status(WithdrawalStatus.PENDING).requestedAt(now).build();
        assertThat(r.isOpen()).isTrue();
        assertThatThrownBy(() -> r.complete(5L, "FT1", 2L, now)).isInstanceOf(IllegalStateException.class);
        r.approve(2L, now);
        assertThat(r.getApprovedByAdminId()).isEqualTo(2L);
        assertThatThrownBy(() -> r.approve(2L, now)).isInstanceOf(IllegalStateException.class);
        r.complete(5L, "FT1", null, now);
        assertThat(r.getStatus()).isEqualTo(WithdrawalStatus.COMPLETED);
        assertThat(r.isOpen()).isFalse();
        assertThatThrownBy(() -> r.reject("OTHER", "x", 2L, now)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectReasonLabelsAreVietnamese() {
        assertThat(WithdrawalService.reasonLabel("ACCOUNT_MISMATCH")).contains("không khớp");
        assertThat(WithdrawalService.reasonLabel("OTHER")).isEqualTo("Lý do khác");
    }
}
