// Làm sạch chữ người dùng nhập cho đánh giá / phản hồi (plan 2026-11-28 C7 D1, D11) — lưu chữ thuần, không HTML
package com.genie.social.review.application;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.parser.Parser;
import org.jsoup.safety.Safelist;

/** Hàm thuần. Giữ xuống dòng; bỏ mọi thẻ HTML; rỗng sau khi làm sạch → {@code null}. */
public final class ReviewText {

    private ReviewText() {
    }

    public static String plain(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw;
        if (text.indexOf('<') >= 0) {
            String cleaned = Jsoup.clean(text, "", Safelist.none(), new Document.OutputSettings().prettyPrint(false));
            text = Parser.unescapeEntities(cleaned, false);
        }
        text = text.replace("\r\n", "\n").strip();
        return text.isEmpty() ? null : text;
    }

    /** Số ký tự theo code point (khớp đếm ký tự của web). */
    public static int length(String text) {
        return text == null ? 0 : text.codePointCount(0, text.length());
    }
}
