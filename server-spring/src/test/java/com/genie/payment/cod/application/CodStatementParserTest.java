package com.genie.payment.cod.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.genie.common.error.BusinessException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Bảng kê COD CSV (plan C4 D16, H07.04). */
class CodStatementParserTest {

    private static byte[] csv(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void readsBomDottedAmountsAndAnyColumnOrder() {
        var lines = CodStatementParser.parse(csv("﻿fee,tracking_code,cod_amount\n"
                + "12.000,GHN1,1.250.000\n\n2000,GHN2,99000\n"));
        assertThat(lines).containsExactly(new CodStatementParser.Line("GHN1", 1_250_000, 12_000),
                new CodStatementParser.Line("GHN2", 99_000, 2_000));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",                                                  // trống
            "tracking_code,cod_amount\nGHN1,1000",              // thiếu cột fee
            "tracking_code,cod_amount,fee\n",                    // không có dòng
            "tracking_code,cod_amount,fee\nGHN1,1000",           // sai số cột
            "tracking_code,cod_amount,fee\nGHN1,1.25,0",         // số lẻ
            "tracking_code,cod_amount,fee\nGHN1,-5,0"})          // số âm
    void rejectsMalformedStatements(String text) {
        assertThatThrownBy(() -> CodStatementParser.parse(csv(text))).isInstanceOf(BusinessException.class);
    }
}
