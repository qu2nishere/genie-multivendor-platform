// Mọi mẫu email dựng được ở cả vi / en (plan 2026-12-06 C11 J04.05; UC-NOT-03 N4, N5)
package com.genie.notification.email;

import static org.assertj.core.api.Assertions.assertThat;

import com.genie.common.mail.MailRenderer;
import com.genie.common.mail.MailTemplate;
import com.genie.notification.email.infra.MailSamples;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

class MailTemplateRenderTest {

    static final MailRenderer RENDERER = new MailRenderer(engine(), "http://localhost:4321");

    static SpringTemplateEngine engine() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        return engine;
    }

    @ParameterizedTest
    @EnumSource(MailTemplate.class)
    void rendersInVietnameseAndEnglish(MailTemplate template) {
        for (String lang : new String[] {"vi", "en"}) {
            MailRenderer.RenderedMail mail = RENDERER.render(template, MailSamples.of(template), Locale.forLanguageTag(lang));
            assertThat(mail.subject()).as(template + " " + lang).isNotBlank().doesNotContain("{code}");
            String markup = mail.html().replaceAll("(?s)<!--.*?-->", "");   // chú thích trong mẫu cũ có nhắc "th:"
            assertThat(markup).as(template + " " + lang)
                    .contains("<title>").doesNotContain("${").doesNotContain("{{").doesNotContain(" th:");
            assertThat(mail.text()).as(template + " " + lang).isNotBlank().doesNotContain("<td").doesNotContain("<p");
        }
    }

    private static MailRenderer.RenderedMail vi(MailTemplate t, Map<String, Object> vars) {
        return RENDERER.render(t, vars, Locale.forLanguageTag("vi"));
    }

    @Test
    void receiptListsEveryOrderItemAndTotals() {
        MailRenderer.RenderedMail mail = vi(MailTemplate.ORDER_PLACED, MailSamples.of(MailTemplate.ORDER_PLACED));

        assertThat(mail.subject()).isEqualTo("Genie Shop đã nhận đơn hàng TR-20261206-000101 +1");
        assertThat(mail.html()).contains("hóa đơn điện tử").contains("TechZone").contains("Nhà Sách Mai")
                .contains("TR-20261206-000101").contains("Tai nghe Bluetooth Genie Pods").contains("Màu đen")
                .contains("× 2").contains("-35.500 ₫").contains("1.190.750 ₫").contains("VNPay — đã thanh toán")
                .contains("Xin chào").contains("Nguyễn Văn An").contains("cid:genie-banner");
        // đơn thứ hai không có giảm giá → không in dòng giảm giá rỗng "-"
        assertThat(mail.html()).doesNotContain(">-</td>");
        assertThat(mail.text()).contains("Tai nghe Bluetooth Genie Pods").contains("1.190.750 ₫")
                .contains("Theo dõi đơn hàng (http://localhost:4321/account/orders)")
                .doesNotContain("Cảm ơn bạn đã mua sắm! Tổng thanh toán");   // dòng xem trước ẩn không vào bản chữ
    }

    @Test
    void codOrderSaysPayOnDelivery() {
        Map<String, Object> vars = new LinkedHashMap<>(MailSamples.of(MailTemplate.ORDER_PLACED));
        vars.put("paymentMethod", "COD");
        vars.put("paidOnline", false);
        assertThat(vi(MailTemplate.ORDER_PLACED, vars).html()).contains("Thanh toán khi nhận hàng (COD)")
                .contains("Tổng cần thanh toán khi nhận hàng").doesNotContain("hóa đơn điện tử");
    }

    @Test
    void emptyOptionalValuesAreLeftOut() {
        Map<String, Object> vars = new LinkedHashMap<>(MailSamples.of(MailTemplate.ORDER_CANCELLED));
        vars.put("reason", "");
        vars.put("refundAmount", "");
        vars.put("refundCoins", "");
        vars.put("voucherRestored", false);
        vars.put("cancelledBy", "SYSTEM");
        String html = vi(MailTemplate.ORDER_CANCELLED, vars).html();
        assertThat(html).contains("tự hủy vì quá hạn thanh toán").doesNotContain("Lý do:")
                .doesNotContain("Hoàn tiền").doesNotContain("Điểm Genie hoàn lại").doesNotContain("Đã trả lại ví voucher");

        String full = vi(MailTemplate.ORDER_CANCELLED, MailSamples.of(MailTemplate.ORDER_CANCELLED)).html();
        assertThat(full).contains("Lý do: Shop tạm hết hàng").contains("704.500 ₫").contains("Đã trả lại ví voucher");
    }

    @Test
    void shopCopyOfCustomerCancellationHasNoRefundBlock() {
        Map<String, Object> vars = new LinkedHashMap<>(MailSamples.of(MailTemplate.ORDER_CANCELLED));
        vars.put("forShop", true);
        vars.put("cancelledBy", "CUSTOMER");
        assertThat(vi(MailTemplate.ORDER_CANCELLED, vars).html()).contains("Khách hàng đã hủy đơn")
                .doesNotContain("Hoàn tiền").doesNotContain("Yêu cầu hủy đơn");
    }

    @Test
    void withdrawalShowsOnlyMaskedAccount() {
        MailRenderer.RenderedMail mail = vi(MailTemplate.WITHDRAWAL_COMPLETED, MailSamples.of(MailTemplate.WITHDRAWAL_COMPLETED));
        assertThat(mail.subject()).isEqualTo("Lệnh rút tiền PAYOUT-0088 đã hoàn tất");
        assertThat(mail.html()).contains("Vietcombank · 0123 •••• 789").contains("FT26340123456");
        assertThat(vi(MailTemplate.WITHDRAWAL_APPROVED, MailSamples.of(MailTemplate.WITHDRAWAL_APPROVED)).html())
                .doesNotContain("Lý do:");
    }

    @Test
    void lostParcelMailTellsTheShopWhereItsMoneyIs() {
        Map<String, Object> vars = new LinkedHashMap<>(MailSamples.of(MailTemplate.LOST_PARCEL_SHOP));
        MailRenderer.RenderedMail paid = vi(MailTemplate.LOST_PARCEL_SHOP, vars);
        assertThat(paid.subject()).contains("TR-20261206-000101");
        assertThat(paid.html()).contains("475.000 ₫").contains("Tiền đã vào ví shop").contains("đường giao tới khách")
                .doesNotContain("đang được giữ");
        vars.put("held", true);
        vars.put("returnLeg", true);
        assertThat(vi(MailTemplate.LOST_PARCEL_SHOP, vars).html()).contains("đang được giữ").contains("đường về shop")
                .doesNotContain("Tiền đã vào ví shop").doesNotContain("đường giao tới khách");
    }

    @Test
    void englishVersionIsTranslated() {
        MailRenderer.RenderedMail mail = RENDERER.render(MailTemplate.REFUND_REQUEST_UPDATE,
                MailSamples.of(MailTemplate.REFUND_REQUEST_UPDATE), Locale.forLanguageTag("en"));
        assertThat(mail.subject()).isEqualTo("Update on return request RR-000045");
        assertThat(mail.html()).contains("The shop needs more evidence").contains("Details:")
                .doesNotContain("Xin chào");
    }
}
