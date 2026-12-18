// Phiếu gửi hàng PDF A6 100×150 mm + mã vạch Code128 (UC-LOG-02 b5; plan C4 D9, H05.03)
package com.genie.shipping.shipment.application;

import com.google.zxing.oned.Code128Writer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.springframework.stereotype.Component;

/**
 * Sinh mỗi lần in (không lưu Silo). Font Noto Sans nhúng (giấy phép OFL — {@code resources/fonts/LICENSE.txt}) để có tiếng
 * Việt; ký tự font không có → {@code ?}. Dòng dài tự xuống dòng; quá 23 dòng sang trang mới, mỗi trang lặp lại mã vạch.
 * Người gọi tự quyết nội dung — <b>không</b> đưa giá hàng vào phiếu.
 */
@Component
public class WaybillPdfRenderer {

    private static final float MM = 72 / 25.4f;
    static final PDRectangle SIZE = new PDRectangle(100 * MM, 150 * MM);
    private static final int LINES_PER_PAGE = 23;
    private static final float MARGIN = 16;
    private static final float FONT_SIZE = 10;

    public byte[] render(String tracking, List<String> lines) {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream bytes = new ByteArrayOutputStream();
             InputStream source = getClass().getResourceAsStream("/fonts/NotoSans-Regular.ttf")) {
            PDType0Font font = PDType0Font.load(doc, source);
            List<String> wrapped = wrap(font, lines);
            boolean[] bars = new Code128Writer().encode(tracking);
            for (int start = 0; start < wrapped.size(); start += LINES_PER_PAGE) {
                PDPage page = new PDPage(SIZE);
                doc.addPage(page);
                try (PDPageContentStream pen = new PDPageContentStream(doc, page)) {
                    float barWidth = (SIZE.getWidth() - 40) / bars.length;
                    for (int i = 0; i < bars.length; i++) {
                        if (bars[i]) {
                            pen.addRect(20 + i * barWidth, SIZE.getHeight() - 48, barWidth, 30);
                        }
                    }
                    pen.fill();
                    pen.beginText();
                    pen.setFont(font, FONT_SIZE);
                    pen.setLeading(14);
                    pen.newLineAtOffset(MARGIN, SIZE.getHeight() - 63);
                    pen.showText(tracking);
                    for (int i = start; i < Math.min(start + LINES_PER_PAGE, wrapped.size()); i++) {
                        pen.newLine();
                        pen.showText(wrapped.get(i));
                    }
                    pen.endText();
                }
            }
            doc.save(bytes);
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Cắt dòng theo bề rộng trang (trừ lề 2 bên), thay ký tự font không hỗ trợ bằng {@code ?}. */
    private static List<String> wrap(PDType0Font font, List<String> lines) throws IOException {
        List<String> wrapped = new ArrayList<>();
        float maxWidth = SIZE.getWidth() - 2 * MARGIN;
        for (String line : lines) {
            StringBuilder current = new StringBuilder();
            for (int ch : line.replaceAll("\\p{Cntrl}", " ").codePoints().toArray()) {
                String glyph = Character.toString(ch);
                try {
                    font.getStringWidth(glyph);
                } catch (IllegalArgumentException unsupported) {
                    glyph = "?";
                }
                if (font.getStringWidth(current + glyph) / 1000 * FONT_SIZE > maxWidth) {
                    wrapped.add(current.toString());
                    current.setLength(0);
                }
                current.append(glyph);
            }
            wrapped.add(current.toString());
        }
        return wrapped;
    }
}
