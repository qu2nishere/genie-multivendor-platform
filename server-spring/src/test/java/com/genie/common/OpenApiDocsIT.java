package com.genie.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.catalog.CatalogITSupport;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

/** {@code /v3/api-docs} mô tả đúng thân yêu cầu thật: tên trường, kiểu lồng, tham số (plan 2026-12-23 T08.03). */
class OpenApiDocsIT extends CatalogITSupport {

    @Test
    void requestBodiesMatchTheRealApi() throws Exception {
        JsonNode docs = new ObjectMapper().readTree(call("/v3/api-docs").getResponse().getContentAsString(StandardCharsets.UTF_8));

        assertThat(fields(docs, "/api/v1/admin/settlements"))
                .contains("kind", "bank_transaction_id", "gross_amount", "order_ids", "invoice_amount");
        assertThat(fields(docs, "/api/v1/auth/otp-challenges")).contains("purpose", "email").doesNotContain("image_object_key");
        assertThat(fields(docs, "/api/v1/auth/registrations")).contains("full_name", "phone_number", "accept_terms");

        // Webhook của GHN và IPN của VNPay giữ tên trường của đối tác (OrderCode, RspCode…).
        List<String> camel = new ArrayList<>();
        docs.path("components").path("schemas").fields().forEachRemaining(s -> s.getValue().path("properties").fieldNames()
                .forEachRemaining(f -> {
                    if (!s.getKey().matches("CarrierWebhook.*|VnpayIpn.*") && !f.equals(f.toLowerCase(Locale.ROOT))) {
                        camel.add(s.getKey() + "." + f);
                    }
                }));
        assertThat(camel).isEmpty();
    }

    @Test
    void serverSideArgumentsAreNotListedAsParameters() throws Exception {
        String docs = call("/v3/api-docs").getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(docs).doesNotContain("\"name\":\"client\"").doesNotContain("ClientInfo");
    }

    private static List<String> fields(JsonNode docs, String path) {
        String ref = docs.path("paths").path(path).path("post").path("requestBody").path("content").path("application/json")
                .path("schema").path("$ref").asText();
        List<String> names = new ArrayList<>();
        docs.path("components").path("schemas").path(ref.substring(ref.lastIndexOf('/') + 1)).path("properties").fieldNames()
                .forEachRemaining(names::add);
        return names;
    }
}
