package com.genie.payment.vnpay.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.payment.vnpay.application.PaymentProperties;
import com.sun.net.httpserver.HttpServer;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

/** Phản hồi thật của API hoàn tiền VNPay sandbox, ghi ngày 2026-12-24 (plan quét toàn diện K01.05). */
class VnpayRefundClientTest {

    private static final String SECRET = "khoa-thu";
    private final ObjectMapper json = new ObjectMapper();
    private HttpServer server;
    private String reply;
    private VnpayRefundClient client;

    @BeforeEach
    void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", x -> {
            byte[] b = reply.getBytes(StandardCharsets.UTF_8);
            x.getResponseHeaders().add("Content-Type", "application/json");
            x.sendResponseHeaders(200, b.length);
            x.getResponseBody().write(b);
            x.close();
        });
        server.start();
        String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
        PaymentProperties props = new PaymentProperties(url,
                new PaymentProperties.Vnpay("http", "TESTTMN", SECRET, url, url, BigDecimal.ZERO, url, 5000), null);
        client = new VnpayRefundClient(props, json, Clock.systemUTC(), RestClient.builder());
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    private VnpayRefundGateway.Outcome refund() {
        return client.refund(new VnpayRefundGateway.RefundCall("RF1", "TR56", "15780070", "20261224152810", 308_000, true,
                "Hoan tien TRDP1", "genie-system", null));
    }

    private VnpayRefundGateway.Outcome query() {
        return client.query(new VnpayRefundGateway.QueryCall("QR1", "TR56", "20261224152810", "Truy van", null));
    }

    @Test
    void unsignedErrorKeepsTheGatewayMessageButProvesNothing() {
        reply = "{\"vnp_ResponseCode\":\"99\",\"vnp_Message\":\"Unexpected error\"}";
        for (VnpayRefundGateway.Outcome o : new VnpayRefundGateway.Outcome[] {refund(), query()}) {
            assertThat(o.result()).isEqualTo(VnpayRefundGateway.Result.FAILED);
            assertThat(o.code()).isEqualTo("ERROR");
            assertThat(o.message()).contains("99").contains("Unexpected error");
        }
        // Mã "09" (đã từ chối hoàn) mà không ký thì cũng không được coi là câu trả lời chắc chắn.
        reply = "{\"vnp_ResponseCode\":\"09\",\"vnp_Message\":\"x\"}";
        assertThat(query().code()).isEqualTo("ERROR");
    }

    @Test
    void successWithoutValidSignatureIsNeverTrusted() {
        reply = "{\"vnp_ResponseCode\":\"00\",\"vnp_TransactionNo\":\"999\"}";
        assertThat(refund().result()).isEqualTo(VnpayRefundGateway.Result.FAILED);
        assertThat(refund().code()).isEqualTo("97");
    }

    @Test
    void signedSuccessReturnsTheGatewayTransaction() throws Exception {
        Map<String, String> r = new LinkedHashMap<>(Map.of("vnp_ResponseId", "a1", "vnp_Command", "refund",
                "vnp_ResponseCode", "00", "vnp_Message", "OK", "vnp_TmnCode", "TESTTMN", "vnp_TxnRef", "TR56",
                "vnp_Amount", "30800000", "vnp_TransactionNo", "15780099"));
        r.put(VnpaySignature.SECURE_HASH,
                VnpayRefundSignature.sign(VnpayRefundSignature.REFUND_RESPONSE_FIELDS, r, SECRET));
        reply = json.writeValueAsString(r);
        assertThat(refund()).extracting(VnpayRefundGateway.Outcome::result, VnpayRefundGateway.Outcome::gatewayRefundId)
                .containsExactly(VnpayRefundGateway.Result.SUCCESS, "15780099");
    }
}
