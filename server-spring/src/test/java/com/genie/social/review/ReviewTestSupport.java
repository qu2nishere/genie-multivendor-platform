package com.genie.social.review;

import com.genie.common.domain.UserRole;
import com.genie.common.security.JwtService;
import com.genie.support.IntegrationTestBase;
import com.genie.support.OrderTestData;
import com.genie.support.TestDataBuilder;
import com.jayway.jsonpath.JsonPath;
import io.minio.StatObjectArgs;
import io.minio.errors.ErrorResponseException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Tiện ích chung cho test chuỗi C7 đánh giá (plan 2026-11-28 C7 R02.04, R03.04…). Đơn hàng dựng thẳng bằng SQL ở trạng thái
 * cần (COMPLETED / DELIVERED…) — luồng đặt / giao / hoàn tất đã có test riêng ở C2 – C5; ở đây chỉ cần dòng hàng thật
 * trong {@code order_items} để đánh giá gắn vào (N2).
 */
public abstract class ReviewTestSupport extends IntegrationTestBase {

    @Autowired
    protected JwtService jwtService;

    protected OrderTestData data;

    @BeforeEach
    void reviewData() {
        data = new OrderTestData(jdbc);
    }

    /** Một đơn với các dòng hàng: {@code orderId}, {@code itemIds} theo thứ tự SKU truyền vào. */
    protected record Bought(long orderId, long buyer, long vendor, List<Long> itemIds, List<Long> productIds) {

        public long item() {
            return itemIds.get(0);
        }

        public long product() {
            return productIds.get(0);
        }
    }

    protected long customer() {
        return createCustomer(uniqueEmail(), PASSWORD).getId();
    }

    protected long shop() {
        return data.shop();
    }

    protected OrderTestData.Sku sku(long vendor) {
        return data.sku(vendor, 200_000, 50);
    }

    /** Đơn {@code status} của {@code buyer} gồm các SKU (cùng shop {@code vendor}). */
    protected Bought order(long buyer, long vendor, String status, OrderTestData.Sku... skus) {
        long orderId = jdbc.queryForObject("""
                INSERT INTO orders (order_code, customer_id, vendor_id, shipping_address_snapshot_json, sub_total, shipping_fee,
                                    grand_total, payment_method, payment_status, funding_status, status, completed_at,
                                    delivered_at, version, created_at, updated_at, is_reviewed)
                VALUES (?, ?, ?, '{}'::jsonb, 200000, 0, 200000, 'COD', 'SUCCESS', 'FUNDED', ?,
                        CASE WHEN ? = 'COMPLETED' THEN now() END, now(), 0, now(), now(), FALSE)
                RETURNING id""", Long.class,
                "TR-T" + UUID.randomUUID().toString().replace("-", "").substring(0, 14), buyer, vendor, status, status);
        List<Long> items = new ArrayList<>();
        List<Long> products = new ArrayList<>();
        for (OrderTestData.Sku s : skus) {
            items.add(jdbc.queryForObject("""
                    INSERT INTO order_items (order_id, product_variant_id, product_name_snapshot, quantity, unit_price,
                                             line_total, gross_amount, commission_rate, commission_amount, vendor_receivable)
                    VALUES (?, ?, 'SP test', 1, 200000, 200000, 200000, 0.05, 10000, 190000) RETURNING id""",
                    Long.class, orderId, s.variantId()));
            products.add(s.productId());
        }
        return new Bought(orderId, buyer, vendor, items, products);
    }

    /** Khách mới mua một SKU mới của shop mới, đơn {@code COMPLETED}. */
    protected Bought completedPurchase() {
        long vendor = shop();
        return order(customer(), vendor, "COMPLETED", sku(vendor));
    }

    protected String auth(long userId) {
        return auth(userId, UserRole.CUSTOMER);
    }

    protected String auth(long userId, UserRole role) {
        return "Bearer " + jwtService.issue(userId, role, 1L).token();
    }

    protected String vendorAuth(long vendorUserId) {
        return auth(vendorUserId, UserRole.VENDOR);
    }

    /** Nhân viên có các quyền cho trước (tiền lệ AuditLogTestSupport.createStaff). */
    protected long staff(String... permissions) {
        long id = customer();
        jdbc.update("UPDATE users SET role = 'STAFF' WHERE id = ?", id);
        jdbc.update("INSERT INTO admin_profiles (user_id, full_name, is_active_moderator, staff_title, created_at, updated_at) "
                + "VALUES (?, 'Nhân viên test', FALSE, NULL, now(), now())", id);
        Long admin = jdbc.queryForObject("SELECT id FROM users WHERE email = 'yen.dh@genie.example'", Long.class);
        for (String p : permissions) {
            jdbc.update("INSERT INTO staff_permissions (staff_user_id, permission, granted_by_admin_id, granted_at) "
                    + "VALUES (?, ?, ?, now())", id, p, admin);
        }
        return id;
    }

    protected String staffAuth(long staffId) {
        return auth(staffId, UserRole.STAFF);
    }

    protected void setName(long userId, String fullName) {
        jdbc.update("UPDATE customer_profiles SET full_name = ? WHERE user_id = ?", fullName, userId);
    }

    // ===== Tệp ảnh / video =====

    protected static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0, 0, 0, 13, 'I', 'H', 'D', 'R'};
    private final HttpClient http = HttpClient.newHttpClient();

    /** Xin link {@code purpose} + PUT tệp lên Silo như trình duyệt; trả khóa {@code tmp/…}. */
    protected String upload(long user, String purpose, String contentType, byte[] bytes) throws Exception {
        var r = mvc.perform(MockMvcRequestBuilders.post("/api/v1/uploads/presigned-urls").header("Authorization", auth(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"purpose\":\"" + purpose + "\",\"content_type\":\"" + contentType + "\",\"content_length\":"
                        + bytes.length + "}")).andReturn();
        String body = r.getResponse().getContentAsString(StandardCharsets.UTF_8);
        if (r.getResponse().getStatus() != 200 && r.getResponse().getStatus() != 201) {
            throw new IllegalStateException("Xin link tải lên lỗi: " + body);
        }
        String url = JsonPath.read(body, "$.data.upload_url");
        HttpRequest put = HttpRequest.newBuilder(URI.create(url)).header("Content-Type", contentType)
                .PUT(HttpRequest.BodyPublishers.ofByteArray(bytes)).build();
        http.send(put, HttpResponse.BodyHandlers.discarding());
        return JsonPath.read(body, "$.data.object_key");
    }

    protected String uploadImage(long user) throws Exception {
        return upload(user, "REVIEW_IMAGE", "image/png", PNG);
    }

    protected static boolean existsInSilo(String key) throws Exception {
        try {
            siloClient().statObject(StatObjectArgs.builder().bucket("review-media").object(key).build());
            return true;
        } catch (ErrorResponseException e) {
            return false;
        }
    }

    // ===== Gọi API =====

    protected ResultActions createReview(long user, String body) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post("/api/v1/me/reviews").header("Authorization", auth(user))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    protected static String reviewBody(long orderItemId, int rating, String content) {
        return "{\"order_item_id\":" + orderItemId + ",\"rating\":" + rating + ",\"content\":"
                + (content == null ? "null" : "\"" + content + "\"") + ",\"is_anonymous\":false}";
    }

    /** Tạo nhanh một đánh giá qua API, trả id. */
    protected long review(Bought b, int rating, String content) throws Exception {
        var r = createReview(b.buyer(), reviewBody(b.item(), rating, content)).andReturn();
        if (r.getResponse().getStatus() != 201) {
            throw new IllegalStateException("Tạo đánh giá lỗi: " + r.getResponse().getContentAsString());
        }
        return Long.parseLong(json(r, "$.data.id"));
    }

    // ===== Đọc CSDL =====

    protected Double productRating(long productId) {
        return jdbc.queryForObject("SELECT rating FROM products WHERE id = ?", Double.class, productId);
    }

    protected BigDecimal shopRating(long vendor) {
        return jdbc.queryForObject("SELECT rating_avg FROM vendor_profiles WHERE user_id = ?", BigDecimal.class, vendor);
    }

    protected int shopRatingCount(long vendor) {
        return jdbc.queryForObject("SELECT rating_count FROM vendor_profiles WHERE user_id = ?", Integer.class, vendor);
    }

    protected boolean orderReviewed(long orderId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT is_reviewed FROM orders WHERE id = ?", Boolean.class,
                orderId));
    }

    protected int coinBalance(long userId) {
        var b = jdbc.queryForList("SELECT balance FROM user_coins WHERE user_id = ?", Integer.class, userId);
        return b.isEmpty() ? 0 : b.get(0);
    }

    protected static String unique() {
        return TestDataBuilder.uniqueWord();
    }
}
