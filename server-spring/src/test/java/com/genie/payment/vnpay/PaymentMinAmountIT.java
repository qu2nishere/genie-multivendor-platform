package com.genie.payment.vnpay;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.promotion.stacking.PromotionCheckoutTestSupport;
import com.genie.support.OrderTestData;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** Mức tối thiểu của phương thức thanh toán (Policy_Thanh_Toan_Toi_Thieu mục 5.2, 7, 9; plan P04.07; bài D4). */
class PaymentMinAmountIT extends PromotionCheckoutTestSupport {

    private long user;
    private long addr;

    /** Giỏ một dòng, shop tự miễn ship nên tổng tiền = giá hàng sau giảm. */
    private OrderTestData.Sku sku(long price) {
        long shop = data.shop();
        data.pickup(shop, 79, "26740");
        data.freeship(shop, 1);
        return data.sku(shop, price, 10);
    }

    private long buyerWithAddress() {
        user = buyer();
        addr = data.address(user, 79, "26740", true);
        return user;
    }

    private String body(String method, String extra, long... lines) {
        return "{\"cart_item_ids\":" + ids(lines) + ",\"address_id\":" + addr + extra
                + (method == null ? "" : ",\"payment_method\":\"" + method + "\"") + "}";
    }

    private ResultActions repay(long session, String method) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post("/api/v1/me/checkout-sessions/" + session + "/payments")
                .header(HttpHeaders.AUTHORIZATION, auth(user)).header("Idempotency-Key", OrderTestData.key())
                .contentType(MediaType.APPLICATION_JSON).content("{\"payment_method\":\"" + method + "\"}"));
    }

    private int sessions() {
        return jdbc.queryForObject("SELECT count(*) FROM checkout_sessions WHERE user_id = ?", Integer.class, user);
    }

    @Test
    void vnpayOpensExactlyAtFiveThousand() throws Exception {
        buyerWithAddress();
        long low = addLine(user, sku(4_999).variantId(), 1);
        previewBody(user, body(null, ",\"vouchers\":{}", low)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.payment_methods[0].method").value("VNPAY"))
                .andExpect(jsonPath("$.data.payment_methods[0].is_available").value(false))
                .andExpect(jsonPath("$.data.payment_methods[0].reason").value("BELOW_MIN_AMOUNT"))
                .andExpect(jsonPath("$.data.payment_methods[0].min_amount").value(5_000))
                .andExpect(jsonPath("$.data.payment_methods[1].method").value("VIETQR"))
                .andExpect(jsonPath("$.data.payment_methods[1].is_available").value(true))
                .andExpect(jsonPath("$.data.payment_methods[2].method").value("COD"))
                .andExpect(jsonPath("$.data.payment_methods[2].is_available").value(true));
        long exact = addLine(user, sku(5_000).variantId(), 1);
        previewBody(user, body(null, ",\"vouchers\":{}", exact)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.payment_methods[0].is_available").value(true));
        placeBody(user, body("VNPAY", "", exact)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.payment.payment_url").isNotEmpty());
    }

    @Test
    void directCallBelowMinimumLeavesNothingBehind() throws Exception {
        buyerWithAddress();
        OrderTestData.Sku s = sku(20_000);
        long line = addLine(user, s.variantId(), 1);
        long v = platformFixed(15_000, 10);
        coins(user, 3_000);
        String extra = ",\"use_coins\":true,\"coin_limit\":500,\"vouchers\":" + vouchers(v, null, null, null);
        placeBody(user, body("VNPAY", extra, line)).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("GNE-PAY-4221"))
                .andExpect(jsonPath("$.details.method").value("VNPAY"))
                .andExpect(jsonPath("$.details.amount").value(4_500))
                .andExpect(jsonPath("$.details.min_amount").value(5_000));
        assertThat(sessions()).isZero();
        assertThat(data.reserved(s.variantId())).isZero();
        assertThat(usedCount(v)).isZero();
        assertThat(coinBalance(user)).isEqualTo(3_000);
        assertThat(data.cartLines(user)).isEqualTo(1);
        // cùng giỏ, VietQR → đặt được
        placeBody(user, body("VIETQR", extra, line)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.summary.grand_total").value(4_500))
                .andExpect(jsonPath("$.data.payment_methods[0].is_available").value(false));
        assertThat(usedCount(v)).isEqualTo(1);
    }

    @Test
    void usingFewerCoinsUnlocksVnpay() throws Exception {
        buyerWithAddress();
        coins(user, 3_000);
        long line = addLine(user, sku(6_000).variantId(), 1);
        previewBody(user, body(null, ",\"vouchers\":{},\"use_coins\":true", line)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summary.grand_total").value(3_000))
                .andExpect(jsonPath("$.data.payment_methods[0].coin_reduction_needed").value(2_000));
        String less = ",\"vouchers\":{},\"use_coins\":true,\"coin_limit\":1000";
        previewBody(user, body(null, less, line)).andExpect(jsonPath("$.data.summary.grand_total").value(5_000))
                .andExpect(jsonPath("$.data.coins.balance").value(3_000))
                .andExpect(jsonPath("$.data.payment_methods[0].is_available").value(true));
        placeBody(user, body("VNPAY", less, line)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.summary.coin_discount").value(1_000));
        assertThat(coinBalance(user)).isEqualTo(2_000);
    }

    @Test
    void minimumIsCheckedOnTheWholeSession() throws Exception {
        buyerWithAddress();
        long a = addLine(user, sku(3_000).variantId(), 1);
        long b = addLine(user, sku(3_000).variantId(), 1);
        placeBody(user, body("VNPAY", "", a, b)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.orders.length()").value(2))
                .andExpect(jsonPath("$.data.summary.grand_total").value(6_000));
    }

    @Test
    void switchingToVnpayBelowMinimumKeepsThePendingTransaction() throws Exception {
        buyerWithAddress();
        long line = addLine(user, sku(3_000).variantId(), 1);
        long session = Long.parseLong(json(placeBody(user, body("VIETQR", "", line)).andExpect(status().isCreated())
                .andReturn(), "$.data.id"));
        repay(session, "VNPAY").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("GNE-PAY-4221"));
        assertThat(jdbc.queryForList("SELECT status FROM payment_transactions WHERE checkout_session_id = ?", String.class,
                session)).containsExactly("PENDING");
        assertThat(jdbc.queryForObject("SELECT payment_method FROM orders WHERE checkout_session_id = ?", String.class,
                session)).isEqualTo("VIETQR");
        repay(session, "COD").andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("COMPLETED"));
    }
}
