package com.genie.payment.sepay.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.genie.payment.sepay.application.ContentCodeParser.ParsedCode;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Tách mã TR / TRRF / TRWD trong nội dung chuyển khoản (plan C3 E06.07). */
class ContentCodeParserTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "TR123|TR|123",
            "tr 123|TR|123",
            "tr.123 Nguyen Van A chuyen tien|TR|123",
            "MBVCB.1234.TR987.CT tu 0123|TR|987",
            "TRRF55 hoan tien|TRRF|55",
            "trwd 77|TRWD|77",
            "Thanh toan TR-0042|TR|42"})
    void findsTheCode(String content, String prefix, long id) {
        assertThat(ContentCodeParser.parse(content, null)).contains(new ParsedCode(prefix, id));
    }

    @Test
    void refundCodeIsNotMistakenForPayment() {
        assertThat(ContentCodeParser.parse("TRRF12", null).map(ParsedCode::prefix)).contains("TRRF");
    }

    @Test
    void fallsBackToTheSepayCodeField() {
        assertThat(ContentCodeParser.parse("chuyen tien an trua", "TR9")).contains(new ParsedCode("TR", 9));
    }

    @Test
    void orderCodeIsNotAPaymentCode() {
        assertThat(ContentCodeParser.parse("GHN COD TR-20261224-000001", null)).isEmpty();
        assertThat(ContentCodeParser.parse("Don TR-20261224-000001 ma TR 45", null)).contains(new ParsedCode("TR", 45));
        assertThat(ContentCodeParser.parse("TR20", null)).contains(new ParsedCode("TR", 20));
    }

    @Test
    void noCodeGivesEmpty() {
        assertThat(ContentCodeParser.parse("chuyen tien an trua", null)).isEqualTo(Optional.empty());
        assertThat(ContentCodeParser.parse(null, " ")).isEmpty();
        assertThat(ContentCodeParser.parse("TRAN VAN A", null)).isEmpty();
    }
}
