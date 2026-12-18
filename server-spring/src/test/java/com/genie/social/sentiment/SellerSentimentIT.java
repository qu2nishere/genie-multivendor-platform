package com.genie.social.sentiment;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.support.OrderTestData;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/** UC-AI-07 b5 — thống kê cảm xúc của shop (API 10.9; plan 2026-11-28 C7 R06.05 — D17). */
class SellerSentimentIT extends SentimentTestSupport {

    private ResultActions stats(long vendor, String query) throws Exception {
        return mvc.perform(get("/api/v1/seller/analytics/sentiment" + (query == null ? "" : "?" + query))
                .header("Authorization", vendorAuth(vendor)));
    }

    @Test
    void countsConfidentVisibleResultsWithWeeklyTrendAndTopProducts() throws Exception {
        // đồng hồ test: 2026-06-08 07:00Z = 14:00 thứ Hai giờ VN
        long vendor = shop();
        OrderTestData.Sku keyboard = sku(vendor);
        OrderTestData.Sku mouse = sku(vendor);
        OffsetDateTime today = now().minusHours(1);
        OffsetDateTime lastWeek = now().minusDays(3);                 // thứ Sáu tuần trước (VN)
        analyzed(order(customer(), vendor, "COMPLETED", keyboard), 1, "kẹt phím", today, "NEGATIVE", 0.95);
        analyzed(order(customer(), vendor, "COMPLETED", keyboard), 2, "lỗi", lastWeek, "NEGATIVE", 0.8);
        analyzed(order(customer(), vendor, "COMPLETED", mouse), 2, "hơi tệ", today, "NEGATIVE", 0.7);
        analyzed(order(customer(), vendor, "COMPLETED", mouse), 5, "tốt", today, "POSITIVE", 0.9);
        analyzed(order(customer(), vendor, "COMPLETED", mouse), 3, "tạm", lastWeek, "NEUTRAL", 0.65);
        analyzed(order(customer(), vendor, "COMPLETED", mouse), 4, "ổn", today, "POSITIVE", 0.5);       // < 0,6 — bỏ
        long hidden = analyzed(order(customer(), vendor, "COMPLETED", mouse), 1, "spam", today, "NEGATIVE", 0.99);
        jdbc.update("UPDATE product_reviews SET is_visible = FALSE WHERE id = ?", hidden);                 // ẩn — bỏ
        analyzed(order(customer(), vendor, "COMPLETED", mouse), 5, "rất tốt", now().minusDays(10), "POSITIVE", 0.9); // kỳ trước

        stats(vendor, "range=7d").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.analyzed_count").value(5))
                .andExpect(jsonPath("$.data.positive").value(1))
                .andExpect(jsonPath("$.data.neutral").value(1))
                .andExpect(jsonPath("$.data.negative").value(3))
                .andExpect(jsonPath("$.data.previous_positive").value(1))
                .andExpect(jsonPath("$.data.most_negative_product.product_id").value(keyboard.productId()))
                .andExpect(jsonPath("$.data.most_negative_product.negative").value(2))
                .andExpect(jsonPath("$.data.top_negative_products", hasSize(2)))
                .andExpect(jsonPath("$.data.weekly", hasSize(2)))
                .andExpect(jsonPath("$.data.weekly[0].week_start").value("2026-06-01"))
                .andExpect(jsonPath("$.data.weekly[0].negative").value(1))
                .andExpect(jsonPath("$.data.weekly[1].week_start").value("2026-06-08"))
                .andExpect(jsonPath("$.data.weekly[1].positive").value(1));
        stats(vendor, "range=today").andExpect(jsonPath("$.data.analyzed_count").value(3));
        stats(vendor, "range=custom&from=2026-05-25&to=2026-06-08").andExpect(jsonPath("$.data.analyzed_count").value(6));
        stats(vendor, "range=1y").andExpect(status().isUnprocessableEntity());
        stats(vendor, "range=custom&from=2026-06-08&to=2026-06-01").andExpect(status().isUnprocessableEntity());
    }

    @Test
    void newCallbackResultClearsTheCachedStats() throws Exception {
        long vendor = shop();
        Bought b = order(customer(), vendor, "COMPLETED", sku(vendor));
        long id = analyzed(b, 1, "tệ", now().minusHours(1), null, 0);
        stats(vendor, "range=7d").andExpect(jsonPath("$.data.analyzed_count").value(0));

        callback(id, TOKEN, result("NEGATIVE", 0.9)).andExpect(status().isOk());
        await(() -> {
            try {
                return stats(vendor, "range=7d").andReturn().getResponse().getContentAsString().contains("\"negative\":1");
            } catch (Exception e) {
                return false;
            }
        });
    }
}
