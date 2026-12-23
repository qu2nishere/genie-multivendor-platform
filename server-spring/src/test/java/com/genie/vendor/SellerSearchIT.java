// GET /seller/search (plan 2026-12-23 rà soát F07.01; API_SPEC 10.1b)
package com.genie.vendor;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.common.domain.UserRole;
import com.genie.order.order.BuyerOrderTestSupport;
import com.genie.support.TestDataBuilder;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

class SellerSearchIT extends BuyerOrderTestSupport {

    private ResultActions search(long vendor, String q) throws Exception {
        return mvc.perform(get("/api/v1/seller/search").param("q", q).param("limit", "50")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.issue(vendor, UserRole.VENDOR, 1L).token()))
                .andExpect(status().isOk());
    }

    private ResultActions nothing(long vendor, String q) throws Exception {
        return search(vendor, q).andExpect(jsonPath("$.data.orders", hasSize(0)))
                .andExpect(jsonPath("$.data.products", hasSize(0)));
    }

    @Test
    void findsOrdersByCodeAndCustomerOnlyInTheCallersShop() throws Exception {
        One mine = cod(200_000);
        One other = cod(200_000);
        String code = jdbc.queryForObject("SELECT order_code FROM orders WHERE id = ?", String.class, mine.orderId());
        String name = "Khách " + TestDataBuilder.uniqueWord();
        jdbc.update("UPDATE customer_profiles SET full_name = ? WHERE user_id IN (?, ?)", name, mine.buyer(), other.buyer());

        search(mine.vendor(), code).andExpect(jsonPath("$.data.orders[*].id", contains((int) mine.orderId())))
                .andExpect(jsonPath("$.data.orders[0].code").value(code))
                .andExpect(jsonPath("$.data.orders[0].customer_name").value(name))
                .andExpect(jsonPath("$.data.orders[0].status").value("NEW"));
        // tên khách không dấu, cả hai shop đều có khách này nhưng mỗi shop chỉ thấy đơn của mình
        search(mine.vendor(), name.replace("Khách", "khach"))
                .andExpect(jsonPath("$.data.orders[*].id", contains((int) mine.orderId())));
        nothing(other.vendor(), code);
    }

    @Test
    void findsProductsWithLiteralWildcardsAndCapsEachGroup() throws Exception {
        TestDataBuilder data = new TestDataBuilder(jdbc);
        TestDataBuilder.Shop shop = data.shop().create();
        TestDataBuilder.Shop stranger = data.shop().create();
        String word = TestDataBuilder.uniqueWord();
        long percent = data.product(shop).name("Áo 100% cotton " + word).create();
        long underscore = data.product(shop).name("Cáp usb_c " + word).create();
        for (int i = 0; i < 5; i++) {
            data.product(shop).name("Ốp lưng " + word + " " + i).create();
        }

        search(shop.userId(), "0%").andExpect(jsonPath("$.data.products[*].id", contains((int) percent)));
        search(shop.userId(), "b_c").andExpect(jsonPath("$.data.products[*].id", contains((int) underscore)));
        nothing(shop.userId(), "%%");
        nothing(shop.userId(), "__");
        search(shop.userId(), word).andExpect(jsonPath("$.data.products", hasSize(5)));
        nothing(stranger.userId(), word);
    }

    @Test
    void returnsNothingForShortQueriesAndUnverifiedShops() throws Exception {
        TestDataBuilder data = new TestDataBuilder(jdbc);
        TestDataBuilder.Shop shop = data.shop().create();
        String word = TestDataBuilder.uniqueWord();
        data.product(shop).name(word).create();
        search(shop.userId(), word).andExpect(jsonPath("$.data.products", hasSize(1)));

        nothing(shop.userId(), " " + word.charAt(0) + " ");
        nothing(shop.userId(), "");
        jdbc.update("UPDATE vendor_profiles SET kyc_status = 'PENDING' WHERE user_id = ?", shop.userId());
        nothing(shop.userId(), word);
    }
}
