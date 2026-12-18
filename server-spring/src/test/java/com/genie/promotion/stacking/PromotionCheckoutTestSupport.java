package com.genie.promotion.stacking;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.genie.order.checkout.CheckoutTestSupport;
import com.genie.promotion.coin.application.CoinBalanceHasher;
import com.genie.support.OrderTestData;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** Tiện ích IT chuỗi C6 (plan C6 X03.04, X04.04, X05.03): voucher dựng bằng SQL, ví Điểm khớp băm, gọi 6.8 / 6.9 / 6.10. */
public abstract class PromotionCheckoutTestSupport extends CheckoutTestSupport {

    @Autowired
    protected CoinBalanceHasher hasher;

    /** Voucher đang chạy theo đồng hồ test. {@code type} ∈ SHOP / PLATFORM / FREESHIP. */
    protected long voucher(String type, Long vendor, String discountType, long value, Long cap, long minOrder, int limit,
                           int perUser, String sponsor) {
        Instant now = clock.instant();
        String code = "C6" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        return jdbc.queryForObject("""
                INSERT INTO vouchers (code, title, scope, type, discount_type, discount_value, max_discount_cap,
                    min_order_value, usage_limit, usage_per_user, used_count, priority, vendor_id, valid_from, valid_to,
                    is_active, version, total_discount_used, sponsor_type)
                VALUES (?, ?, 'ALL', ?, ?, ?, ?, ?, ?, ?, 0, ?, ?, ?, ?, TRUE, 0, 0, ?) RETURNING id""", Long.class,
                code, "Voucher " + code, type, discountType, value, cap, minOrder, limit, perUser,
                "SHOP".equals(type) ? 1 : "PLATFORM".equals(type) ? 2 : 3, vendor,
                Timestamp.from(now.minus(Duration.ofDays(1))), Timestamp.from(now.plus(Duration.ofDays(30))), sponsor);
    }

    protected long shopFixed(long vendor, long value) {
        return voucher("SHOP", vendor, "FIXED_AMOUNT", value, null, 0, 100, 5, "VENDOR");
    }

    protected long platformFixed(long value, int limit) {
        return voucher("PLATFORM", null, "FIXED_AMOUNT", value, null, 0, limit, 5, "PLATFORM");
    }

    protected long freeship(Long cap) {
        return voucher("FREESHIP", null, "FREESHIP", cap == null ? 0 : cap, cap, 0, 100, 5, "PLATFORM");
    }

    /** Ví Điểm {@code amount} (một lô hết hạn sau 12 tháng), băm khớp. */
    protected void coins(long user, int amount) {
        jdbc.update("INSERT INTO coin_transactions (user_id, amount, type, label, expires_at, created_at) "
                + "VALUES (?, ?, 'CHECK_IN', 'test', ?, now())", user, amount,
                Timestamp.from(clock.instant().plus(Duration.ofDays(365))));
        jdbc.update("INSERT INTO user_coins (user_id, balance, version, balance_hash, last_updated) VALUES (?, ?, 0, ?, now())",
                user, amount, hasher.hash(user, amount));
    }

    protected int coinBalance(long user) {
        Integer b = jdbc.queryForObject("SELECT coalesce((SELECT balance FROM user_coins WHERE user_id = ?), 0)",
                Integer.class, user);
        return b == null ? 0 : b;
    }

    protected int usedCount(long voucherId) {
        return jdbc.queryForObject("SELECT used_count FROM vouchers WHERE id = ?", Integer.class, voucherId);
    }

    protected ResultActions previewBody(long user, String body) throws Exception {
        return mvc.perform(post("/api/v1/me/checkout/preview").header(HttpHeaders.AUTHORIZATION, auth(user))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    protected ResultActions placeBody(long user, String body) throws Exception {
        return mvc.perform(post("/api/v1/me/checkout-sessions").header(HttpHeaders.AUTHORIZATION, auth(user))
                .header("Idempotency-Key", OrderTestData.key()).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    protected ResultActions picker(long user, String body) throws Exception {
        return mvc.perform(post("/api/v1/me/checkout/applicable-vouchers").header(HttpHeaders.AUTHORIZATION, auth(user))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    protected ResultActions cancelOrder(long user, long orderId) throws Exception {
        return mvc.perform(post("/api/v1/me/orders/" + orderId + "/cancel").header(HttpHeaders.AUTHORIZATION, auth(user))
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason_code\":\"CHANGE_ADDRESS\",\"note\":null}"));
    }

    /** {@code "vouchers": {...}} — {@code shopId} = {@code vendor_profiles.id}. */
    protected static String vouchers(Long platform, Long freeship, Long shopId, Long shopVoucher) {
        String shops = shopId == null ? "[]" : "[{\"shop_id\":" + shopId + ",\"voucher_id\":" + shopVoucher + "}]";
        return "{\"platform_voucher_id\":" + platform + ",\"freeship_voucher_id\":" + freeship + ",\"shop_vouchers\":"
                + shops + "}";
    }

    protected static String ids(long... cartItemIds) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < cartItemIds.length; i++) {
            sb.append(i == 0 ? "" : ",").append(cartItemIds[i]);
        }
        return sb.append("]").toString();
    }
}
