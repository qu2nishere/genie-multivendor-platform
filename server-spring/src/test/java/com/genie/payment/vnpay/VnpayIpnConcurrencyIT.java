package com.genie.payment.vnpay;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.genie.payment.PaymentTestSupport;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/**
 * TS 14 kịch bản tiền "IPN trùng": VNPay gửi IPN 5 lần song song + trình duyệt về Return cùng lúc → đơn chỉ được ghi nhận
 * thanh toán MỘT lần (một nhóm bút toán, tồn kho trừ một lần) — plan C3 N10, E05.08.
 */
class VnpayIpnConcurrencyIT extends PaymentTestSupport {

    @Test
    void concurrentIpnsAndReturnRecordThePaymentExactlyOnce() throws Exception {
        Placed p = placeTwoShops("VNPAY");
        String code = latestCode(p.sessionId());
        Map<String, String> params = vnpayCallback(code, p.amount(), true);
        int stockBefore = data.stock(p.a().variantId());

        ExecutorService pool = Executors.newFixedThreadPool(6);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<String>> results = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            results.add(pool.submit(() -> {
                go.await();
                return ipn(params).andReturn().getResponse().getContentAsString();
            }));
        }
        Future<Integer> ret = pool.submit(() -> {
            go.await();
            return mvc.perform(withParams(get("/api/v1/payments/vnpay/return"), params)).andReturn().getResponse()
                    .getStatus();
        });
        go.countDown();
        List<String> bodies = new ArrayList<>();
        for (Future<String> f : results) {
            bodies.add(f.get(60, TimeUnit.SECONDS));
        }
        assertThat(ret.get(60, TimeUnit.SECONDS)).isEqualTo(302);
        pool.shutdown();

        assertThat(bodies.stream().filter(b -> b.contains("\"RspCode\":\"00\""))).hasSize(1);
        assertThat(bodies.stream().filter(b -> b.contains("\"RspCode\":\"02\""))).hasSize(4);
        assertThat(txStatus(code)).isEqualTo("SUCCESS");
        assertThat(data.stock(p.a().variantId())).isEqualTo(stockBefore - 2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM escrow_ledgers e JOIN orders o ON o.id = e.order_id WHERE "
                + "o.checkout_session_id = ?", Integer.class, p.sessionId())).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM financial_ledger l JOIN orders o ON o.id = l.order_id WHERE "
                + "o.checkout_session_id = ? AND l.event_type = 'ESCROW_IN' AND l.account = 'GATEWAY_CLEARING'",
                Integer.class, p.sessionId())).isEqualTo(2);
    }
}
