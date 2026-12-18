package com.genie.shipping.shipment.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.IntStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

/** Phiếu A6 (plan C4 D9, H05.04): mở được, khổ 100×150 mm, có tiếng Việt, dài thì sang trang. */
class WaybillPdfRendererTest {

    private final WaybillPdfRenderer renderer = new WaybillPdfRenderer();

    @Test
    void rendersA6PageWithVietnameseText() throws Exception {
        byte[] pdf = renderer.render("GHN-TR-20261203-000001",
                List.of("Đơn hàng TR-20261203-000001", "Người nhận: Nguyễn Văn Ánh", "1 × Áo thun cổ tròn"));
        try (var doc = Loader.loadPDF(pdf)) {
            assertThat(doc.getNumberOfPages()).isEqualTo(1);
            var box = doc.getPage(0).getMediaBox();
            assertThat(box.getWidth() / 72 * 25.4).isCloseTo(100, org.assertj.core.data.Offset.offset(0.5));
            assertThat(box.getHeight() / 72 * 25.4).isCloseTo(150, org.assertj.core.data.Offset.offset(0.5));
            String text = new PDFTextStripper().getText(doc);
            assertThat(text).contains("Đơn hàng", "Nguyễn Văn Ánh", "GHN-TR-20261203-000001");
        }
    }

    @Test
    void longLabelsFlowOntoMorePages() throws Exception {
        var lines = IntStream.range(0, 40).mapToObj(i -> "1 × Sản phẩm số " + i).toList();
        try (var doc = Loader.loadPDF(renderer.render("GHN-1", lines))) {
            assertThat(doc.getNumberOfPages()).isEqualTo(2);
        }
    }
}
