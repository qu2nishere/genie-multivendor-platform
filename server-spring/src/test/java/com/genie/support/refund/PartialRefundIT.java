package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.order.order.application.AutoCompleteOrdersJob;
import com.genie.support.OrderTestData;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Hoàn một phần nhiều lần không vượt số đã trả (TS 14), tự hoàn tất đơn hoàn một phần (plan C8 N2, D24). */
class PartialRefundIT extends RefundTestSupport {

    @Autowired
    AutoCompleteOrdersJob autoComplete;

    @Test
    void twoPartialRefundsAddUpToExactlyWhatTheCustomerPaid() throws Exception {
        One o = deliveredOrder("VNPAY", 33_333, 3);
        long first = openRefund(o, "REFUND_ONLY", 1);
        seller(o.vendor(), first, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
        assertThat(orderStatus(o.orderId())).isEqualTo("PARTIALLY_REFUNDED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("HELD");

        long second = openRefund(o, "REFUND_ONLY", 2);
        assertThat(escrowStatus(o.orderId())).isEqualTo("DISPUTED");
        seller(o.vendor(), second, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());

        assertThat(orderStatus(o.orderId())).isEqualTo("REFUNDED");
        assertThat(refunded(o.orderId())).isEqualTo(grandTotal(o.orderId()));
        assertThat(escrowStatus(o.orderId())).isEqualTo("REFUNDED");
        BigDecimal txRefunded = jdbc.queryForObject("SELECT refunded_amount FROM payment_transactions "
                + "WHERE checkout_session_id = ? AND status = 'REFUNDED'", BigDecimal.class, o.sessionId());
        assertThat(txRefunded.longValue()).isEqualTo(grandTotal(o.orderId()));
    }

    @Test
    void concurrentRequestsOpenOnlyOne() throws Exception {
        One o = deliveredOrder("VNPAY", 20_000, 2);
        long item = itemId(o.orderId());
        List<String> k1 = imageAndVideo(o.buyer());
        List<String> k2 = imageAndVideo(o.buyer());
        ExecutorService pool = Executors.newFixedThreadPool(2);
        List<Callable<Integer>> calls = new ArrayList<>();
        for (List<String> keys : List.of(k1, k2)) {
            calls.add(() -> createRefund(o.buyer(), o.orderId(), "REFUND_ONLY", "DEFECTIVE",
                    List.<long[]>of(new long[] {item, 1}), keys, null, OrderTestData.key()).andReturn().getResponse()
                    .getStatus());
        }
        List<Integer> codes = new ArrayList<>();
        for (Future<Integer> f : pool.invokeAll(calls)) {
            codes.add(f.get());
        }
        pool.shutdown();
        assertThat(codes).containsExactlyInAnyOrder(201, 409);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refund_requests WHERE order_id = ?", Integer.class,
                o.orderId())).isEqualTo(1);
    }

    @Test
    void partiallyRefundedOrderIsCompletedAndRemainderPaidOutAfterSevenDays() throws Exception {
        One o = deliveredOrder("VNPAY", 50_000, 2, now().minusDays(2));
        long id = openRefund(o, "REFUND_ONLY", 1);
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
        assertThat(orderStatus(o.orderId())).isEqualTo("PARTIALLY_REFUNDED");
        BigDecimal net = (BigDecimal) escrow(o.orderId()).get("net_amount");
        BigDecimal before = wallet(o.vendor());
        jdbc.update("UPDATE escrow_ledgers SET created_at = ? WHERE order_id = ?", now().minusDays(1), o.orderId());   // đồng hồ thử khác giờ thật
        // Gross Amount của ký quỹ đã bớt phần hoàn → doanh thu trên ví shop không được trừ phần hoàn thêm lần nữa
        mvc.perform(get("/api/v1/seller/wallet").header("Authorization", vendorAuth(o.vendor())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.revenue_30d.value").value(50_000));
        mvc.perform(get("/api/v1/seller/orders/" + o.orderId()).header("Authorization", vendorAuth(o.vendor())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.money.subtotal").value(100_000))
                .andExpect(jsonPath("$.data.money.refunded").value(50_000))
                .andExpect(jsonPath("$.data.money.gross_amount").value(50_000))
                .andExpect(jsonPath("$.data.money.commission").value(2_500))
                .andExpect(jsonPath("$.data.money.net_amount").value(47_500));

        clock.advance(Duration.ofDays(6));
        autoComplete.run();

        assertThat(orderStatus(o.orderId())).isEqualTo("COMPLETED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("RELEASED");
        assertThat(wallet(o.vendor()).subtract(before)).isEqualByComparingTo(net);
    }

    @Test
    void lateRequestRefundedAfterTheWindowCompletesTheOrderImmediately() throws Exception {
        One o = deliveredOrder("VNPAY", 45_000, 2, now().minusDays(6));
        long id = openRefund(o, "REFUND_ONLY", 1);
        clock.advance(Duration.ofDays(2));   // shop duyệt khi đã quá 7 ngày kể từ lúc giao
        seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
        assertThat(orderStatus(o.orderId())).isEqualTo("COMPLETED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("RELEASED");
    }
}
