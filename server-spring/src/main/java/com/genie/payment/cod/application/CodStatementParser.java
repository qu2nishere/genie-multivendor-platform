package com.genie.payment.cod.application;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class CodStatementParser {
    private CodStatementParser() {}
    public record Line(String trackingCode,long amount,long fee) {}

    public static List<Line> parse(byte[] bytes) {
        var rows = new String(bytes,StandardCharsets.UTF_8).replaceFirst("^\\uFEFF","").lines().iterator();
        if (!rows.hasNext()) throw invalid();
        var header = Arrays.stream(rows.next().split(",",-1)).map(String::strip).toList();
        int code = header.indexOf("tracking_code"), amount = header.indexOf("cod_amount"), fee = header.indexOf("fee");
        if (code<0 || amount<0 || fee<0) throw invalid();
        List<Line> out = new ArrayList<>();
        while (rows.hasNext()) {
            String row = rows.next();
            if (row.isBlank()) continue;
            String[] fields = row.split(",",-1);
            if (fields.length != header.size() || out.size()>=10000) throw invalid();
            out.add(new Line(fields[code].strip(),money(fields[amount]),money(fields[fee])));
        }
        if (out.isEmpty()) throw invalid();
        return out;
    }

    private static long money(String text) {
        String v = text.strip();
        if (!v.matches("[0-9]{1,15}|[0-9]{1,3}(?:\\.[0-9]{3}){1,4}")) throw invalid();
        return Long.parseLong(v.replace(".",""));
    }

    private static BusinessException invalid() {
        return new BusinessException(ErrorCode.VALIDATION_FAILED,"Bảng kê COD không đúng định dạng.");
    }
}
