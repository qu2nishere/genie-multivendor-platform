// Bản chữ thuần của email HTML (multipart/alternative — plan 2026-12-06 C11 N4, J04.00)
package com.genie.common.mail;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;

/**
 * Chuyển HTML email thành chữ thuần dễ đọc: bỏ phần ẩn (dòng xem trước), ảnh, {@code <head>}; khối / dòng bảng xuống
 * dòng, ô bảng cách nhau " — "; liên kết ghi kèm địa chỉ {@code Nhãn (https://…)}. Không nhận HTML do người dùng nhập.
 */
public final class PlainText {

    private PlainText() {
    }

    public static String of(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        Document doc = Jsoup.parse(html);
        doc.select("head, style, script, img").remove();
        doc.select("[style~=(?i)display\\s*:\\s*none]").remove();
        StringBuilder out = new StringBuilder();
        walk(doc.body(), out);
        return tidy(out.toString());
    }

    private static void walk(Node node, StringBuilder out) {
        for (Node child : node.childNodes()) {
            if (child instanceof TextNode t) {
                if (t.isBlank()) {     // khoảng trắng giữa thẻ: một dấu cách, không tạo dòng trống
                    if (out.length() > 0 && !Character.isWhitespace(out.charAt(out.length() - 1))) {
                        out.append(' ');
                    }
                } else {
                    out.append(t.text().replace(' ', ' '));
                }
            } else if (child instanceof Element e) {
                String tag = e.normalName();
                switch (tag) {
                    case "br" -> out.append('\n');
                    case "a" -> {
                        String label = e.text().trim();
                        String href = e.attr("href");
                        out.append(label);
                        if (href.startsWith("http") && !href.equals(label)) {
                            out.append(" (").append(href).append(')');
                        }
                    }
                    case "td", "th" -> {
                        walk(e, out);
                        out.append(" — ");
                    }
                    case "tr", "li" -> {      // một dòng
                        newline(out);
                        walk(e, out);
                        newline(out);
                    }
                    case "p", "div", "h1", "h2", "h3", "h4", "table" -> {   // một đoạn — cách đoạn khác một dòng trống
                        out.append("\n\n");
                        walk(e, out);
                        out.append("\n\n");
                    }
                    default -> walk(e, out);
                }
            }
        }
    }

    private static void newline(StringBuilder out) {
        if (out.length() > 0 && out.charAt(out.length() - 1) != '\n') {
            out.append('\n');
        }
    }

    /** Gộp khoảng trắng, bỏ dấu " — " thừa cuối dòng, tối đa một dòng trống liên tiếp. */
    private static String tidy(String raw) {
        StringBuilder sb = new StringBuilder();
        boolean blank = false;
        for (String line : raw.split("\n")) {
            String l = line.replaceAll("[ \\t]+", " ").trim();
            while (l.endsWith("—")) {
                l = l.substring(0, l.length() - 1).trim();
            }
            while (l.startsWith("—")) {
                l = l.substring(1).trim();
            }
            if (l.isEmpty()) {
                if (!blank && sb.length() > 0) {
                    sb.append('\n');
                }
                blank = true;
            } else {
                sb.append(l).append('\n');
                blank = false;
            }
        }
        return sb.toString().trim();
    }
}
