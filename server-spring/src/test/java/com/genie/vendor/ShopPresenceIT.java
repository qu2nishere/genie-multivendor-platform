package com.genie.vendor;

import static org.assertj.core.api.Assertions.assertThat;

import com.genie.catalog.CatalogITSupport;
import com.genie.common.domain.UserRole;
import com.genie.common.security.JwtService;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

/** "Đang hoạt động" ở trang shop và trang sản phẩm là thật, kể cả khi cache đang ấm (UC-CAT-16; plan 2026-12-24 SL03). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ShopPresenceIT extends CatalogITSupport {

    @LocalServerPort
    int port;

    @Autowired
    JwtService jwtService;

    private final WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
    private final List<StompSession> sessions = new ArrayList<>();

    @AfterEach
    void disconnect() {
        sessions.stream().filter(StompSession::isConnected).forEach(StompSession::disconnect);
    }

    private StompSession openTab(long userId) throws Exception {
        StompHeaders headers = new StompHeaders();
        headers.add(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.issue(userId, UserRole.VENDOR, 1L).token());
        StompSession s = client.connectAsync("ws://localhost:" + port + "/ws", new WebSocketHttpHeaders(), headers,
                new StompSessionHandlerAdapter() { }).get(5, TimeUnit.SECONDS);
        sessions.add(s);
        return s;
    }

    /** Kết nối / ngắt kết nối đi qua luồng riêng của broker nên chờ tối đa 5 giây. */
    private void assertOnline(long shopId, long productId, boolean expected) throws Exception {
        Instant until = Instant.now().plus(Duration.ofSeconds(5));
        boolean shop;
        boolean product;
        do {
            shop = read(call("/api/v1/public/shops/" + shopId), "$.data.is_online");
            product = read(call("/api/v1/public/products/" + productId), "$.data.shop.is_online");
            if (shop == expected && product == expected) {
                return;
            }
            Thread.sleep(100);
        } while (Instant.now().isBefore(until));
        assertThat(List.of(shop, product)).containsOnly(expected);
    }

    @Test
    void followsTheOwnersConnectionsEvenWithAWarmCache() throws Exception {
        var shop = data.shop().create();
        long product = data.product(shop).sku(1000, 1).create();
        assertOnline(shop.shopId(), product, false);          // nạp cache khi chủ shop vắng mặt

        StompSession first = openTab(shop.userId());
        assertOnline(shop.shopId(), product, true);
        StompSession second = openTab(shop.userId());
        first.disconnect();
        Thread.sleep(300);
        assertOnline(shop.shopId(), product, true);           // còn một tab
        second.disconnect();
        assertOnline(shop.shopId(), product, false);
    }

    @Test
    void ownerIdStaysOutOfThePublicResponse() throws Exception {
        var shop = data.shop().create();
        assertThat(call("/api/v1/public/shops/" + shop.shopId()).getResponse().getContentAsString())
                .doesNotContain("vendor_user_id");
    }
}
