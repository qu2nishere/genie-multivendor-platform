// Xem trước mẫu email với dữ liệu mẫu — chỉ máy dev (plan 2026-12-06 C11 D11, J04.04)
package com.genie.notification.email.infra;

import com.genie.common.mail.MailRenderer;
import com.genie.common.mail.MailTemplate;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.thymeleaf.ITemplateEngine;

/**
 * {@code GET /api/v1/dev/mail-preview} — danh sách mẫu; {@code GET /api/v1/dev/mail-preview/{TEMPLATE}?lang=vi|en&format=html|text}
 * — HTML / chữ thuần dựng từ {@link MailSamples} (không gửi thư, không dữ liệu thật). Ảnh {@code cid:} không hiện trong
 * trình duyệt nên bản xem trước dùng đầu thư bằng chữ thay banner. Chỉ có ở profile {@code local}.
 */
@RestController
@Profile("local")
@RequestMapping("/api/v1/dev/mail-preview")
public class DevMailPreviewController {

    private static final Logger log = LoggerFactory.getLogger(DevMailPreviewController.class);

    private final MailRenderer renderer;

    public DevMailPreviewController(ITemplateEngine templateEngine,
                                    @Value("${genie.web-url:http://localhost:4321}") String webUrl) {
        this.renderer = new MailRenderer(templateEngine, webUrl);
        log.warn("Profile local — bật xem trước email /api/v1/dev/mail-preview (không dùng cho production)");
    }

    @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
    public String index() {
        return "<!doctype html><meta charset=utf-8><title>Mẫu email Genie</title><h1>Mẫu email</h1><ul>"
                + Arrays.stream(MailTemplate.values()).map(t -> "<li>" + t.name()
                        + " — <a href=\"mail-preview/" + t.name() + "?lang=vi\">vi</a> · <a href=\"mail-preview/" + t.name()
                        + "?lang=en\">en</a> · <a href=\"mail-preview/" + t.name() + "?format=text\">chữ thuần</a></li>")
                .collect(Collectors.joining()) + "</ul>";
    }

    @GetMapping("/{template}")
    public ResponseEntity<String> preview(@PathVariable String template,
                                          @RequestParam(defaultValue = "vi") String lang,
                                          @RequestParam(defaultValue = "html") String format) {
        MailTemplate t;
        try {
            t = MailTemplate.valueOf(template.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
        Map<String, Object> vars = new HashMap<>(MailSamples.of(t));
        vars.put("bannerUrl", null);
        vars.put("lightUrl", null);
        MailRenderer.RenderedMail mail = renderer.render(t, vars, Locale.forLanguageTag(lang));
        if ("text".equals(format)) {
            return ResponseEntity.ok().contentType(new MediaType("text", "plain", java.nio.charset.StandardCharsets.UTF_8))
                    .body("Tiêu đề: " + mail.subject() + "\n\n" + mail.text());
        }
        return ResponseEntity.ok().contentType(new MediaType("text", "html", java.nio.charset.StandardCharsets.UTF_8))
                .body(mail.html());
    }
}
