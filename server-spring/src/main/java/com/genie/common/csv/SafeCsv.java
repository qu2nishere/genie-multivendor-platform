package com.genie.common.csv;

import java.io.IOException;
import java.io.Writer;

/**
 * Ghi CSV cho Excel (dùng chung báo cáo sàn + sổ cái — plan C10 D7, D8; cùng luật với {@code AuditLogCsvWriter}): BOM UTF-8,
 * thoát RFC 4180, <b>vô hiệu công thức</b> (ô chữ bắt đầu bằng {@code = + - @}, tab, CR thêm {@code '} — chống CSV
 * injection; số âm truyền vào dưới dạng số nên không bị đổi), xuống dòng CRLF.
 */
public final class SafeCsv {

    static final String BOM = "\uFEFF";

    private final Writer out;

    public SafeCsv(Writer out) {
        this.out = out;
    }

    public SafeCsv bom() throws IOException {
        out.write(BOM);
        return this;
    }

    /** Một dòng; {@link Number} ghi nguyên dạng, giá trị khác qua {@link #cell(String)}; {@code null} = ô rỗng. */
    public SafeCsv row(Object... cells) throws IOException {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) {
                out.write(',');
            }
            Object c = cells[i];
            out.write(c == null ? "" : c instanceof Number n ? n.toString() : cell(c.toString()));
        }
        out.write("\r\n");
        return this;
    }

    public void flush() throws IOException {
        out.flush();
    }

    public static String cell(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        String v = value;
        char first = v.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            v = "'" + v;
        }
        if (v.indexOf(',') >= 0 || v.indexOf('"') >= 0 || v.indexOf('\n') >= 0 || v.indexOf('\r') >= 0) {
            v = "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }
}
