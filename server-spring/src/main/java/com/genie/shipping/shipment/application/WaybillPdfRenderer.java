package com.genie.shipping.shipment.application;

import com.google.zxing.oned.Code128Writer;
import java.io.*;
import java.util.List;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.springframework.stereotype.Component;

@Component
public class WaybillPdfRenderer {
    private static final PDRectangle SIZE = new PDRectangle(100*72/25.4f,150*72/25.4f);

    public byte[] render(String tracking, List<String> lines) {
        try (var doc = new PDDocument(); var bytes = new ByteArrayOutputStream();
             var source = getClass().getResourceAsStream("/fonts/NotoSans-Regular.ttf")) {
            var font = PDType0Font.load(doc,source);
            var wrapped = new java.util.ArrayList<String>();
            for (String line : lines) {
                StringBuilder current = new StringBuilder();
                for (int ch : line.replaceAll("\\p{Cntrl}"," ").codePoints().toArray()) {
                    String glyph = Character.toString(ch);
                    try { font.getStringWidth(glyph); } catch (IllegalArgumentException unsupported) { glyph = "?"; }
                    if (font.getStringWidth(current + glyph)*0.01f > SIZE.getWidth()-32) {
                        wrapped.add(current.toString());
                        current.setLength(0);
                    }
                    current.append(glyph);
                }
                wrapped.add(current.toString());
            }
            for (int start=0; start<wrapped.size(); start+=23) {
                var page = new PDPage(SIZE);
                doc.addPage(page);
                try (var pen = new PDPageContentStream(doc,page)) {
                    boolean[] bars = new Code128Writer().encode(tracking);
                    float width = (SIZE.getWidth()-40)/bars.length;
                    for (int i=0;i<bars.length;i++) {
                        if (bars[i]) pen.addRect(20+i*width,SIZE.getHeight()-48,width,30);
                    }
                    pen.fill();
                    pen.beginText();
                    pen.setFont(font,10);
                    pen.setLeading(14);
                    pen.newLineAtOffset(16,SIZE.getHeight()-63);
                    pen.showText(tracking);
                    for (int i=start;i<Math.min(start+23,wrapped.size());i++) {
                        pen.newLine();
                        pen.showText(wrapped.get(i));
                    }
                    pen.endText();
                }
            }
            doc.save(bytes);
            return bytes.toByteArray();
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
