package com.genie.auth.oauth.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.genie.auth.oauth.application.IdentityClaims;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Đổi code + lấy danh tính Zalo khi Zalo trả JSON với Content-Type {@code text/json} (lỗi 500 ở v0.2.3). */
class ZaloIdentityProviderClientTest {

    private static final MediaType TEXT_JSON = MediaType.parseMediaType("text/json;charset=utf-8");

    private MockRestServiceServer server;
    private ZaloIdentityProviderClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new ZaloIdentityProviderClient("app-1", "secret-1",
                ZaloIdentityProviderClient.acceptTextJson(builder).build());
    }

    private void tokenResponds(String body, MediaType type) {
        server.expect(requestTo(ZaloIdentityProviderClient.TOKEN_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("secret_key", "secret-1"))
                .andExpect(content().formDataContains(Map.of("app_id", "app-1", "code", "code-1",
                        "grant_type", "authorization_code", "code_verifier", "verifier-1")))
                .andRespond(withSuccess(body, type));
    }

    private void meResponds(String body, MediaType type) {
        server.expect(requestTo(ZaloIdentityProviderClient.ME_ENDPOINT))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("access_token", "tok-1"))
                .andRespond(withSuccess(body, type));
    }

    private IdentityClaims exchange() {
        return client.exchange("code-1", "verifier-1", "https://genie.test/auth/oauth-callback", null);
    }

    @Test
    void readsTextJsonFromTokenAndProfile() {
        tokenResponds("{\"access_token\":\"tok-1\",\"expires_in\":\"3600\"}", TEXT_JSON);
        meResponds("{\"error\":0,\"id\":\"987\",\"name\":\"Nguyễn Văn Á\","
                + "\"picture\":{\"data\":{\"url\":\"https://s120.zadn.vn/a.jpg\"}}}", TEXT_JSON);

        assertThat(exchange()).isEqualTo(
                new IdentityClaims("987", null, false, "Nguyễn Văn Á", "https://s120.zadn.vn/a.jpg"));
        server.verify();
    }

    @Test
    void stillReadsApplicationJson() {
        tokenResponds("{\"access_token\":\"tok-1\"}", MediaType.APPLICATION_JSON);
        meResponds("{\"error\":0,\"id\":\"987\",\"name\":\"An\"}", MediaType.APPLICATION_JSON);

        assertThat(exchange().subject()).isEqualTo("987");
        server.verify();
    }

    @Test
    void tokenErrorInTextJsonIsOauthInvalidNotServerError() {
        tokenResponds("{\"error\":-14003,\"error_name\":\"Invalid code\"}", TEXT_JSON);

        assertOauthInvalid();
    }

    @Test
    void profileErrorInTextJsonIsOauthInvalid() {
        tokenResponds("{\"access_token\":\"tok-1\"}", TEXT_JSON);
        meResponds("{\"error\":-501,\"message\":\"restricted\"}", TEXT_JSON);

        assertOauthInvalid();
    }

    private void assertOauthInvalid() {
        assertThatThrownBy(this::exchange).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.OAUTH_INVALID));
        server.verify();
    }
}
