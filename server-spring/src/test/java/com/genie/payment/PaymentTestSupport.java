package com.genie.payment;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.order.checkout.CheckoutTestSupport;
import com.genie.payment.vnpay.application.VnpaySignature;
import com.genie.support.OrderTestData.Sku;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Tiện ích chung cho IT chuỗi C3: đặt phiên online, dựng IPN có chữ ký đúng (khóa test-vnpay-secret). */
public abstract class PaymentTestSupport extends CheckoutTestSupport {

    protected static final String SECRET = "test-vnpay-secret";

    /** Một phiên online 2 shop (2 SKU) — trả {buyer, sessionId, skuA, skuB} qua record. */
    protected record Placed(long buyer, long sessionId, Sku a, Sku b, long amount) {
    }

    protected Placed placeTwoShops(String method) throws Exception {
        long u = buyer();
        long addr = data.address(u, 79, "26740", true);
        long shopA = data.shop();
        data.pickup(shopA, 79, "26740");
        long shopB = data.shop();
        data.pickup(shopB, 1, "00001");
        Sku a = data.sku(shopA, 200_000, 10);
        Sku b = data.sku(shopB, 150_000, 5);
        long la = addLine(u, a.variantId(), 2);
        long lb = addLine(u, b.variantId(), 1);
        var r = place(u, addr, method, la, lb).andExpect(status().isCreated()).andReturn();
        return new Placed(u, Long.parseLong(json(r, "$.data.id")), a, b,
                Long.parseLong(json(r, "$.data.summary.grand_total")));
    }

    protected Placed placeOneShop(String method, long price) throws Exception {
        long u = buyer();
        long addr = data.address(u, 79, "26740", true);
        long shop = data.shop();
        data.pickup(shop, 79, "26740");
        Sku a = data.sku(shop, price, 10);
        long line = addLine(u, a.variantId(), 1);
        var r = place(u, addr, method, line).andExpect(status().isCreated()).andReturn();
        return new Placed(u, Long.parseLong(json(r, "$.data.id")), a, null,
                Long.parseLong(json(r, "$.data.summary.grand_total")));
    }

    protected String latestCode(long sessionId) {
        Long id = jdbc.queryForObject("SELECT max(id) FROM payment_transactions WHERE checkout_session_id = ?", Long.class,
                sessionId);
        return "TR" + id;
    }

    protected String txStatus(String code) {
        return jdbc.queryForObject("SELECT status FROM payment_transactions WHERE id = ?", String.class,
                Long.parseLong(code.substring(2)));
    }

    /** Tham số IPN / Return như VNPay gửi (đã ký). */
    protected static Map<String, String> vnpayCallback(String txnRef, long amount, boolean ok) {
        Map<String, String> p = new LinkedHashMap<>();
        p.put("vnp_Amount", String.valueOf(amount * 100));
        p.put("vnp_BankCode", "NCB");
        p.put("vnp_OrderInfo", "Thanh toan don hang");
        p.put("vnp_PayDate", "20260608142500");
        p.put("vnp_ResponseCode", ok ? "00" : "24");
        p.put("vnp_TmnCode", "TESTTMN");
        p.put("vnp_TransactionNo", String.valueOf(10_000_000 + Math.abs(txnRef.hashCode() % 89_999_999)));
        p.put("vnp_TransactionStatus", ok ? "00" : "02");
        p.put("vnp_TxnRef", txnRef);
        return signed(p);
    }

    protected static Map<String, String> signed(Map<String, String> p) {
        Map<String, String> m = new LinkedHashMap<>(p);
        m.remove(VnpaySignature.SECURE_HASH);
        m.put(VnpaySignature.SECURE_HASH, VnpaySignature.sign(m, SECRET));
        return m;
    }

    protected ResultActions ipn(Map<String, String> params) throws Exception {
        return mvc.perform(withParams(get("/api/v1/payments/vnpay/ipn"), params));
    }

    protected static MockHttpServletRequestBuilder withParams(MockHttpServletRequestBuilder b, Map<String, String> p) {
        p.forEach(b::param);
        return b;
    }
}
