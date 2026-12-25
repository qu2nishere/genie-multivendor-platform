// GET /public/brands/verified (plan 2026-12-23 rà soát F07.02; API_SPEC 5.18)
package com.genie.catalog.brand;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.catalog.brand.application.BrandService;
import com.genie.common.cache.JsonCache;
import com.genie.support.IntegrationTestBase;
import com.genie.support.TestDataBuilder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

class VerifiedBrandIT extends IntegrationTestBase {

    @Autowired
    BrandService brands;
    @Autowired
    JsonCache cache;

    private ResultActions verified() throws Exception {
        return mvc.perform(get("/api/v1/public/brands/verified")).andExpect(status().isOk());
    }

    @Test
    void listsVerifiedBrandsAndRefreshesWhenOneIsVerified() throws Exception {
        TestDataBuilder data = new TestDataBuilder(jdbc);
        String yes = "A " + TestDataBuilder.uniqueWord();
        String no = "B " + TestDataBuilder.uniqueWord();
        long yesId = data.brand(yes, true);
        long noId = data.brand(no, false);
        cache.evict("catalog:verified_brands");     // chèn thẳng CSDL — bỏ danh sách cũ trong cache

        verified().andExpect(jsonPath("$.data[*].name", hasItem(yes))).andExpect(jsonPath("$.data[*].name", not(hasItem(no))))
                .andExpect(jsonPath("$.data[?(@.id == %d)].logo_url", yesId).exists());

        brands.verifyIfProposed(noId);              // Staff duyệt sản phẩm đầu tiên → danh sách trong cache phải mới
        verified().andExpect(jsonPath("$.data[*].name", hasItem(no)));
    }
}
