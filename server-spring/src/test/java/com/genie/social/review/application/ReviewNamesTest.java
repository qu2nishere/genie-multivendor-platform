package com.genie.social.review.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Che tên đánh giá ẩn danh + làm sạch chữ (plan 2026-11-28 C7 R03.04 — D1, D5). */
class ReviewNamesTest {

    @Test
    void masksFirstAndLastCodePoint() {
        assertThat(ReviewNames.mask("Lê Hoàng")).isEqualTo("L***g");
        assertThat(ReviewNames.mask("  Ánh  ")).isEqualTo("Á***h");
        assertThat(ReviewNames.mask("Y")).isEqualTo("Y***");
        assertThat(ReviewNames.mask("")).isEqualTo("***");
        assertThat(ReviewNames.mask(null)).isEqualTo("***");
        assertThat(ReviewNames.mask("An😀")).isEqualTo("A***😀");
    }

    @Test
    void displayUsesRealNameUnlessAnonymous() {
        assertThat(ReviewNames.display("Trần Thị Mai", "mai@genie.vn", false)).isEqualTo("Trần Thị Mai");
        assertThat(ReviewNames.display("Trần Thị Mai", "mai@genie.vn", true)).isEqualTo("T***i");
        assertThat(ReviewNames.display(null, "kh92@genie.vn", false)).isEqualTo("k***2");
        assertThat(ReviewNames.display(" ", "kh92@genie.vn", true)).isEqualTo("k***2");
    }

    @Test
    void plainTextDropsHtmlButKeepsLineBreaks() {
        assertThat(ReviewText.plain("<b>Hay</b> &amp; <script>alert(1)</script>rẻ")).isEqualTo("Hay & rẻ");
        assertThat(ReviewText.plain("Dòng 1\r\nDòng 2  ")).isEqualTo("Dòng 1\nDòng 2");
        assertThat(ReviewText.plain("   ")).isNull();
        assertThat(ReviewText.plain("<p></p>")).isNull();
        assertThat(ReviewText.plain(null)).isNull();
        assertThat(ReviewText.plain("Giá < 200k vẫn ổn")).isEqualTo("Giá < 200k vẫn ổn");
        assertThat(ReviewText.length("ổn😀")).isEqualTo(3);
    }
}
