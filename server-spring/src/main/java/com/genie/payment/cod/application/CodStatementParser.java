// Đọc bảng kê COD CSV (plan C4 D16, H07.02) — UTF-8 / BOM, cột tracking_code, cod_amount, fee; số có dấu chấm ngăn cách
package com.genie.payment.cod.application;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.regex.Pattern;

/** Sai cột / sai số / quá {@value #MAX_LINES} dòng → {@code 422 GNE-VAL-4220}. Ô có dấu phẩy trong ngoặc kép không hỗ trợ. */
public final class CodStatementParser {

    static final int MAX_LINES = 10_000;
    /** {@code 1250000} hoặc {@code 1.250.000}. */
    private static final Pattern MONEY = Pattern.compile("[0-9]{1,15}|[0-9]{1,3}(?:\\.[0-9]{3}){1,4}");

    private CodStatementParser() {
    }

    public record Line(String trackingCode, long amount, long fee) {
    }

    public static List<Line> parse(byte[] bytes) {
        Iterator<String> rows = new String(bytes, StandardCharsets.UTF_8).replaceFirst("^\\uFEFF", "").lines().iterator();
        if (!rows.hasNext()) {
            throw invalid("Bảng kê trống.");
        }
        List<String> header = Arrays.stream(rows.next().split(",", -1)).map(String::strip).toList();
        int code = header.indexOf("tracking_code");
        int amount = header.indexOf("cod_amount");
        int fee = header.indexOf("fee");
        if (code < 0 || amount < 0 || fee < 0) {
            throw invalid("Thiếu cột tracking_code, cod_amount hoặc fee.");
        }
        List<Line> out = new ArrayList<>();
        int lineNo = 1;
        while (rows.hasNext()) {
            String row = rows.next();
            lineNo++;
            if (row.isBlank()) {
                continue;
            }
            String[] fields = row.split(",", -1);
            if (fields.length != header.size() || out.size() >= MAX_LINES) {
                throw invalid("Dòng " + lineNo + " sai số cột hoặc bảng kê quá dài.");
            }
            out.add(new Line(fields[code].strip(), money(fields[amount], lineNo), money(fields[fee], lineNo)));
        }
        if (out.isEmpty()) {
            throw invalid("Bảng kê không có dòng nào.");
        }
        return out;
    }

    private static long money(String text, int lineNo) {
        String v = text.strip();
        if (!MONEY.matcher(v).matches()) {
            throw invalid("Dòng " + lineNo + ": số tiền không hợp lệ.");
        }
        return Long.parseLong(v.replace(".", ""));
    }

    private static BusinessException invalid(String detail) {
        return new BusinessException(ErrorCode.VALIDATION_FAILED, "Bảng kê COD không đúng định dạng. " + detail);
    }
}
