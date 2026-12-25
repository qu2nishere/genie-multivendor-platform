package com.genie.catalog.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.genie.catalog.CatalogITSupport;
import org.junit.jupiter.api.Test;

/**
 * Hạn mức 60 lượt / phút tính theo địa chỉ của KHÁCH, kể cả khi web gọi thay lúc dựng trang (API_SPEC 0.11; plan
 * 2026-12-23 N01). MockMvc gọi từ 127.0.0.1, đóng vai máy chạy web trong mạng tin cậy.
 */
class SearchRateLimitIT extends CatalogITSupport {

    static final int LIMIT = 60;

    @Test
    void oneVisitorUsingUpTheLimitDoesNotBlockAnother() throws Exception {
        for (int i = 0; i < LIMIT; i++) {
            assertThat(open("203.0.113.7")).isEqualTo(200);
        }
        assertThat(open("203.0.113.7")).isEqualTo(429);
        assertThat(open("198.51.100.9")).isEqualTo(200);
    }

    /** nginx nối địa chỉ thật vào cuối chuỗi, nên phần đầu do khách tự khai không đổi được người bị tính. */
    @Test
    void forgedAddressesDoNotResetTheLimit() throws Exception {
        for (int i = 0; i < LIMIT; i++) {
            assertThat(open("10.9.8." + i + ", 203.0.113.8")).isEqualTo(200);
        }
        assertThat(open("1.2.3.4, 203.0.113.8")).isEqualTo(429);
    }

    private int open(String forwardedFor) throws Exception {
        return mvc.perform(get("/api/v1/public/products").param("size", "1")
                .header("X-Forwarded-For", forwardedFor)).andReturn().getResponse().getStatus();
    }
}
