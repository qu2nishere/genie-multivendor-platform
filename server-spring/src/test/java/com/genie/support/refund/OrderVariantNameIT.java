package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.common.mail.MailTemplate;
import com.genie.support.OrderTestData.Sku;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Shop, khách, email, phiếu gửi hàng và yêu cầu trả hàng cùng hiện một tên biến thể — tên chụp lúc đặt, không đổi theo shop
 * (plan 2026-12-23 N04). Cùng thuộc tính với các IT giao hàng để dùng chung ngữ cảnh Spring.
 */
@TestPropertySource(properties = {"GHN_WEBHOOK_SECRET=c4-test", "CARRIER_MODE=stub"})
class OrderVariantNameIT extends RefundTestSupport {

    private static final String NAME = "Đen / 42";

    private One order(String variantName, String attributes) throws Exception {
        long buyer = buyer();
        long address = data.address(buyer, 79, "26740", true);
        long shop = data.shop();
        data.pickup(shop, 79, "26740");
        Sku sku = data.sku(shop, 100_000, 10);
        jdbc.update("UPDATE product_variants SET variant_name = ?, attributes_json = CAST(? AS jsonb) WHERE id = ?",
                variantName, attributes, sku.variantId());
        long session = Long.parseLong(json(place(buyer, address, "COD", addLine(buyer, sku.variantId(), 1))
                .andExpect(status().isCreated()).andReturn(), "$.data.id"));
        long id = jdbc.queryForObject("SELECT id FROM orders WHERE checkout_session_id = ?", Long.class, session);
        return new One(id, buyer, shop, sku.variantId(), session);
    }

    private ResultActions asSeller(One o, String path) throws Exception {
        return mvc.perform(get("/api/v1/seller" + path).header(HttpHeaders.AUTHORIZATION, vendorAuth(o.vendor())));
    }

    private void step(One o, String action, String body) throws Exception {
        var req = post("/api/v1/seller/orders/" + o.orderId() + action)
                .header(HttpHeaders.AUTHORIZATION, vendorAuth(o.vendor())).header("Idempotency-Key", "vn-" + o.orderId());
        mvc.perform(body == null ? req : req.contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is2xxSuccessful());
    }

    private String skuOf(One o) {
        return jdbc.queryForObject("SELECT sku FROM product_variants WHERE id = ?", String.class, o.variantId());
    }

    @Test
    void everyoneSeesTheNameTakenWhenTheOrderWasPlaced() throws Exception {
        One o = order(NAME, "{\"Màu\":\"Đen\",\"Cỡ\":\"42\"}");
        String sku = skuOf(o);
        jdbc.update("UPDATE product_variants SET variant_name = 'Trắng / 43' WHERE id = ?", o.variantId());

        asSeller(o, "/orders").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].items[0].variant_name").value(NAME))
                .andExpect(jsonPath("$.data[0].items[0].sku").value(sku));
        asSeller(o, "/orders/" + o.orderId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].variant_name").value(NAME));
        mvc.perform(get("/api/v1/me/orders/" + o.orderId()).header(HttpHeaders.AUTHORIZATION, auth(o.buyer())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].variant_name").value(NAME));

        step(o, "/confirm", null);
        step(o, "/prepare", null);
        step(o, "/shipments", "{\"carrier\":\"GHN\"}");
        byte[] pdf = asSeller(o, "/orders/" + o.orderId() + "/shipping-label").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (var doc = Loader.loadPDF(pdf)) {
            assertThat(new PDFTextStripper().getText(doc)).contains(NAME, "SKU " + sku).doesNotContain("Trắng / 43");
        }
    }

    @Test
    void refundRequestShowsTheSameNameToShopAndCustomer() throws Exception {
        One o = order(NAME, "{}");
        jdbc.update("UPDATE product_variants SET variant_name = 'Trắng / 43' WHERE id = ?", o.variantId());
        shipment(o.orderId(), now().minusDays(3));
        delivered(o.orderId(), now().minusDays(2));
        long id = openRefund(o, "REFUND_ONLY", 1);

        asSeller(o, "/refund-requests").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].items[0].variant_name").value(NAME))
                .andExpect(jsonPath("$.data[0].items[0].sku").value(skuOf(o)));
        mvc.perform(get("/api/v1/me/refund-requests/" + id).header(HttpHeaders.AUTHORIZATION, auth(o.buyer())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].variant_name").value(NAME));
    }

    @Test
    @SuppressWarnings("unchecked")
    void orderMailUsesTheName() throws Exception {
        One o = order(NAME, "{}");
        String to = jdbc.queryForObject("SELECT email FROM users WHERE id = ?", String.class, o.buyer());
        for (int i = 0; i < 100 && mails.last(to, MailTemplate.ORDER_PLACED).isEmpty(); i++) {
            Thread.sleep(50);
        }
        var orders = (List<Map<String, Object>>) mails.last(to, MailTemplate.ORDER_PLACED).orElseThrow().variables()
                .get("orders");
        assertThat((List<Map<String, Object>>) orders.getFirst().get("items")).first().asInstanceOf(
                org.assertj.core.api.InstanceOfAssertFactories.MAP).containsEntry("variant", NAME);
    }

    @Test
    void variantWithoutNameFallsBackToAttributesThenSku() throws Exception {
        One attributes = order(null, "{\"Dung tích\":\"500ml\"}");
        asSeller(attributes, "/orders").andExpect(jsonPath("$.data[0].items[0].variant_name").value("500ml"));

        One bare = order(null, null);   // sản phẩm một phân loại, không đặt tên
        asSeller(bare, "/orders").andExpect(jsonPath("$.data[0].items[0].variant_name").value(skuOf(bare)));
        mvc.perform(get("/api/v1/me/orders/" + bare.orderId()).header(HttpHeaders.AUTHORIZATION, auth(bare.buyer())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].variant_name").isEmpty());
    }

    @Test
    void nameLongerThanTheColumnDoesNotBlockCheckout() throws Exception {
        One o = order(null, "{\"Ghi chú\":\"" + "x".repeat(400) + "\"}");
        assertThat(jdbc.queryForObject("SELECT length(variant_name_snapshot) FROM order_items WHERE order_id = ?",
                Integer.class, o.orderId())).isEqualTo(255);
    }

    /** Câu điền dữ liệu của V48 chạy lại trên đơn "cũ" (chưa có tên) rồi hoàn tác. */
    @Test
    void migrationFillsOldOrders() throws Exception {
        One named = order("Xanh / L", "{}");
        One attributes = order(null, "{\"Dung tích\":\"500ml\"}");
        String sql = new ClassPathResource("db/migration/V48__order_item_variant_name.sql")
                .getContentAsString(StandardCharsets.UTF_8);
        new TransactionTemplate(txManager).executeWithoutResult(tx -> {
            jdbc.update("UPDATE order_items SET variant_name_snapshot = NULL WHERE order_id IN (?, ?)", named.orderId(),
                    attributes.orderId());
            jdbc.execute(sql.substring(sql.indexOf("UPDATE order_items")));
            String q = "SELECT variant_name_snapshot FROM order_items WHERE order_id = ?";
            assertThat(jdbc.queryForObject(q, String.class, named.orderId())).isEqualTo("Xanh / L");
            assertThat(jdbc.queryForObject(q, String.class, attributes.orderId())).isEqualTo("500ml");
            tx.setRollbackOnly();
        });
    }
}
