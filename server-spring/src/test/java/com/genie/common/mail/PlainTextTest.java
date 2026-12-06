// Bản chữ thuần của email HTML (plan 2026-12-06 C11 N4)
package com.genie.common.mail;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PlainTextTest {

    @Test
    void keepsReadableLinesAndLinks() {
        String html = """
                <html><head><title>T</title><style>p{}</style></head><body>
                <div style="display:none;max-height:0">Dòng xem trước</div>
                <p>Xin chào&nbsp;<b>An</b>,</p>
                <table><tr><td>Mã đơn</td><td>TR-1</td></tr><tr><td>Tổng</td><td>1.000 ₫</td></tr></table>
                <img src="cid:x" alt="logo">
                <a href="https://genie.vn/orders">Xem đơn</a><br>Cảm ơn
                </body></html>""";

        String text = PlainText.of(html);

        assertThat(text).isEqualTo("""
                Xin chào An,

                Mã đơn — TR-1
                Tổng — 1.000 ₫

                Xem đơn (https://genie.vn/orders)
                Cảm ơn""");
    }

    @Test
    void emptyHtmlGivesEmptyText() {
        assertThat(PlainText.of(null)).isEmpty();
        assertThat(PlainText.of("  ")).isEmpty();
    }
}
