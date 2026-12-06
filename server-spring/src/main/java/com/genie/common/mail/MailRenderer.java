// Dựng một email (tiêu đề + HTML + chữ thuần) từ mẫu Thymeleaf — dùng chung cho gửi thật và xem trước (plan C11 D11, N4)
package com.genie.common.mail;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.Context;

/**
 * Thêm biến chung mọi mẫu (ngôn ngữ, thương hiệu, {@code webUrl}) rồi dựng HTML; bản chữ thuần sinh từ HTML
 * ({@link PlainText}).
 */
public class MailRenderer {

    /** Email đã dựng. */
    public record RenderedMail(String subject, String html, String text) {
    }

    private final ITemplateEngine templateEngine;
    private final String webUrl;

    public MailRenderer(ITemplateEngine templateEngine, String webUrl) {
        this.templateEngine = templateEngine;
        this.webUrl = webUrl;
    }

    public RenderedMail render(MailTemplate template, Map<String, Object> variables, Locale locale) {
        Locale loc = normalize(locale);
        Map<String, Object> vars = withDefaults(variables, loc);
        String html = templateEngine.process(template.templateName(), new Context(loc, vars));
        return new RenderedMail(template.subject(loc, vars), html, PlainText.of(html));
    }

    static Locale normalize(Locale locale) {
        return locale != null && "en".equals(locale.getLanguage()) ? Locale.forLanguageTag("en")
                : Locale.forLanguageTag("vi");
    }

    /** Biến chung; khóa đã có (kể cả giá trị {@code null} — vd xem trước tắt ảnh) giữ nguyên. */
    private Map<String, Object> withDefaults(Map<String, Object> variables, Locale loc) {
        Map<String, Object> vars = new HashMap<>(variables == null ? Map.of() : variables);
        Map<String, Object> defaults = new HashMap<>();
        defaults.put("lang", loc.getLanguage());
        defaults.put("appName", "Genie");
        defaults.put("webUrl", webUrl);
        defaults.put("shopName", MailBranding.SHOP_NAME);
        defaults.put("brandColor", MailBranding.BRAND_COLOR);
        defaults.put("brandTint", MailBranding.BRAND_TINT);
        defaults.put("bannerUrl", MailBranding.BANNER_URL);
        defaults.put("bannerWidth", MailBranding.BANNER_WIDTH);
        defaults.put("bannerHeight", MailBranding.BANNER_HEIGHT);
        defaults.put("lightUrl", MailBranding.LIGHT_URL);
        defaults.put("lightWidth", MailBranding.LIGHT_WIDTH);
        defaults.forEach((k, v) -> {
            if (!vars.containsKey(k)) {
                vars.put(k, v);
            }
        });
        return vars;
    }
}
