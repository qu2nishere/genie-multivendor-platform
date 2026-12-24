package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

/**
 * Bộ đếm {@code GET /me} khớp với số trên từng màn; cột "Số đơn" và "Cảnh báo" ở {@code /admin/users} (plan 2026-12-23 N05).
 * Đặt cạnh IT khiếu nại vì cần dựng khiếu nại có phán quyết.
 */
class UserCountersIT extends RefundTestSupport {

    private String read(long user, String path, String expr) throws Exception {
        return json(mvc.perform(get("/api/v1" + path).header(HttpHeaders.AUTHORIZATION, auth(user)))
                .andExpect(status().isOk()).andReturn(), expr);
    }

    private void conversation(long customer, long vendor, int customerUnread, int vendorUnread) {
        jdbc.update("INSERT INTO conversations (customer_id, vendor_id, customer_unread_count, vendor_unread_count, "
                + "last_message_snippet, last_message_at, created_at, updated_at) VALUES (?, ?, ?, ?, 'x', now(), now(), now())",
                customer, vendor, customerUnread, vendorUnread);
    }

    @Test
    void meCountersEqualTheNumbersOnEachScreen() throws Exception {
        long u = buyer();
        long shopA = data.shop();
        long shopB = data.shop();
        addLine(u, data.sku(shopA, 50_000, 10).variantId(), 3);   // giỏ đếm dòng, không đếm số lượng
        addLine(u, data.sku(shopB, 60_000, 10).variantId(), 1);
        conversation(u, shopA, 2, 7);
        conversation(u, shopB, 1, 0);
        for (long shop : new long[] {shopA, shopB}) {
            long shopId = jdbc.queryForObject("SELECT id FROM vendor_profiles WHERE user_id = ?", Long.class, shop);
            mvc.perform(put("/api/v1/me/following/" + shopId).header(HttpHeaders.AUTHORIZATION, auth(u)))
                    .andExpect(status().is2xxSuccessful());
        }
        // chuông chỉ đếm thông báo trong ứng dụng; bảng notifications chứa cả thư chờ gửi
        jdbc.update("INSERT INTO notifications (user_id, type, channel, delivery_status, title, is_read, created_at, template_key, "
                + "recipient_email) VALUES (?, 'SYSTEM_ALERT', 'IN_APP', 'SENT', 'a', FALSE, now(), NULL, NULL), "
                + "(?, 'SYSTEM_ALERT', 'EMAIL', 'SENT', 'a', FALSE, now(), 'ACCOUNT_REACTIVATED', 'a@genie.test')", u, u);

        assertThat(read(u, "/me", "$.data.counters.cart_items")).isEqualTo("2");
        assertThat(read(u, "/me", "$.data.counters.unread_chats")).isEqualTo("3")
                .isEqualTo(read(u, "/me/conversations", "$.summary.unread_total"));
        assertThat(read(u, "/me", "$.data.counters.following_shops")).isEqualTo("2")
                .isEqualTo(read(u, "/me/following", "$.summary.total"));
        assertThat(read(u, "/me", "$.data.counters.unread_notifications"))
                .isEqualTo(read(u, "/me/notifications", "$.summary.unread_count"));
        assertThat(read(u, "/me", "$.data.counters.available_vouchers"))
                .isEqualTo(read(u, "/me/vouchers", "$.summary.counts.ALL"));

        // shop bị khóa biến khỏi trang theo dõi thì bộ đếm cũng giảm
        jdbc.update("UPDATE users SET status = 'SUSPENDED' WHERE id = ?", shopB);
        assertThat(read(u, "/me", "$.data.counters.following_shops"))
                .isEqualTo(read(u, "/me/following", "$.summary.total"));
        jdbc.update("UPDATE users SET status = 'ACTIVE' WHERE id = ?", shopB);
    }

    private void expectUser(long userId, int orders, int warnings) throws Exception {
        String email = jdbc.queryForObject("SELECT email FROM users WHERE id = ?", String.class, userId);
        mvc.perform(get("/api/v1/admin/users").param("q", email)
                        .header(HttpHeaders.AUTHORIZATION, staffToken("MANAGE_USER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].order_count").value(orders))
                .andExpect(jsonPath("$.data[0].warning_count").value(warnings));
    }

    @Test
    void orderCountSkipsCancelledOrders() throws Exception {
        long u = buyer();
        long addr = data.address(u, 79, "26740", true);
        for (int i = 0; i < 3; i++) {
            orderFor(u, addr, "COD", 90_000 + i);
        }
        One cancelled = orderFor(u, addr, "COD", 95_000);
        jdbc.update("UPDATE orders SET status = 'CANCELLED' WHERE id = ?", cancelled.orderId());

        expectUser(u, 3, 0);
    }

    private long resolved(String outcome) throws Exception {
        One o = deliveredOrder("VNPAY", 110_000, 1);
        long id = openRefund(o, "REFUND_ONLY", 1);
        seller(o.vendor(), id, "reject", "{\"reason\":\"Không lỗi\"}").andExpect(status().isOk());
        me(o.buyer(), id, "escalate", null).andExpect(status().isOk());
        admin(staffToken("HANDLE_DISPUTE"), "/disputes/" + id + "/resolve",
                "{\"outcome\":\"" + outcome + "\",\"verdict\":\"Kết luận\"}").andExpect(status().isOk());
        return o.vendor();
    }

    @Test
    void shopWarningCountsOnlyDisputesTheShopLost() throws Exception {
        expectUser(resolved("REFUND_NOW"), 0, 1);
        expectUser(resolved("DENY"), 0, 0);
        expectUser(resolved("CARRIER_FAULT"), 0, 0);
    }

    @Test
    void shopAgreeingToRefundIsNotAWarning() throws Exception {
        One o = deliveredOrder("VNPAY", 112_000, 1);
        long id = openRefund(o, "REFUND_ONLY", 1);
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
        expectUser(o.vendor(), 0, 0);
    }

    @Test
    void customerWarningFollowsHiddenReviews() throws Exception {
        One o = deliveredOrder("COD", 113_000, 1);
        long product = jdbc.queryForObject("SELECT product_id FROM product_variants WHERE id = ?", Long.class, o.variantId());
        long review = jdbc.queryForObject("""
                INSERT INTO product_reviews (product_id, vendor_id, customer_id, order_item_id, rating, comment, is_visible,
                                             created_at)
                VALUES (?, ?, ?, ?, 1, 'spam', TRUE, now()) RETURNING id""", Long.class, product, o.vendor(),
                o.buyer(), itemId(o.orderId()));
        expectUser(o.buyer(), 1, 0);
        jdbc.update("UPDATE product_reviews SET is_visible = FALSE WHERE id = ?", review);
        expectUser(o.buyer(), 1, 1);
        jdbc.update("UPDATE product_reviews SET is_visible = TRUE WHERE id = ?", review);   // nhân viên cho hiện lại
        expectUser(o.buyer(), 1, 0);
    }
}
