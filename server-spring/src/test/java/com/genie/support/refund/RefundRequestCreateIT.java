package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.support.OrderTestData;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

/** UC-SUP-01 — khách gửi yêu cầu trả hàng (plan C8 D1–D5, D9, U03.04). */
class RefundRequestCreateIT extends RefundTestSupport {

    @Test
    void deliveredVnpayOrderOpensRequestAndLocksEscrow() throws Exception {
        One o = deliveredOrder("VNPAY", 200_000, 2);
        long item = itemId(o.orderId());
        var r = createRefund(o.buyer(), o.orderId(), "REFUND_ONLY", "DAMAGED_IN_TRANSIT",
                List.<long[]>of(new long[] {item, 1}), imageAndVideo(o.buyer()), null, OrderTestData.key())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("REQUESTED"))
                .andExpect(jsonPath("$.data.refund_amount").value(200_000))
                .andExpect(jsonPath("$.data.deadline_at").isNotEmpty())
                .andReturn();
        long id = Long.parseLong(json(r, "$.data.id"));
        assertThat(orderStatus(o.orderId())).isEqualTo("RETURN_REQUESTED");
        assertThat(escrowStatus(o.orderId())).isEqualTo("DISPUTED");
        assertThat(rr(id).get("refund_code")).isEqualTo("TRRF" + id);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refund_evidences WHERE refund_request_id = ? "
                + "AND media_url LIKE ?", Integer.class, id, "refund/" + id + "/customer/%")).isEqualTo(2);
        // chi tiết đơn của C5: nút "Xem yêu cầu" thay nút "Trả hàng"
        orderDetail(o.buyer(), o.orderId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.refund_request.id").value(id))
                .andExpect(jsonPath("$.data.allowed_actions[0]").value("VIEW_RETURN"));
        // danh sách + chi tiết của khách
        mvc.perform(get("/api/v1/me/refund-requests").header(HttpHeaders.AUTHORIZATION, auth(o.buyer())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].id").value(id));
        mvc.perform(get("/api/v1/me/refund-requests/" + id).header(HttpHeaders.AUTHORIZATION, auth(o.buyer())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].quantity").value(1))
                .andExpect(jsonPath("$.data.evidence.length()").value(2))
                .andExpect(jsonPath("$.data.evidence[0].url").value(org.hamcrest.Matchers.containsString("X-Amz-")));
    }

    @Test
    void secondOpenRequestAndExpiredOrCompletedOrdersAreRejected() throws Exception {
        One o = deliveredOrder("VNPAY", 120_000, 1);
        openRefund(o, "REFUND_ONLY", 1);
        createRefund(o.buyer(), o.orderId(), "REFUND_ONLY", "DEFECTIVE", List.<long[]>of(new long[] {itemId(o.orderId()), 1}),
                imageAndVideo(o.buyer()), null, OrderTestData.key())
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("GNE-SUP-4092"));

        One late = deliveredOrder("VNPAY", 120_000, 1, now().minusDays(8));
        createRefund(late.buyer(), late.orderId(), "REFUND_ONLY", "DEFECTIVE",
                List.<long[]>of(new long[] {itemId(late.orderId()), 1}), imageAndVideo(late.buyer()), null,
                OrderTestData.key()).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("GNE-SUP-4092"));

        One done = deliveredOrder("VNPAY", 120_000, 1);
        confirmReceipt(done.buyer(), done.orderId()).andExpect(status().isOk());
        assertThat(orderStatus(done.orderId())).isEqualTo("COMPLETED");
        createRefund(done.buyer(), done.orderId(), "REFUND_ONLY", "DEFECTIVE",
                List.<long[]>of(new long[] {itemId(done.orderId()), 1}), imageAndVideo(done.buyer()), null,
                OrderTestData.key()).andExpect(status().isConflict());
    }

    @Test
    void evidenceAndQuantityRules() throws Exception {
        One o = deliveredOrder("VNPAY", 90_000, 2);
        long item = itemId(o.orderId());
        createRefund(o.buyer(), o.orderId(), "REFUND_ONLY", "DEFECTIVE", List.<long[]>of(new long[] {item, 1}),
                List.of(upload(o.buyer(), "jpg")), null, OrderTestData.key())
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("GNE-SUP-4221"));
        createRefund(o.buyer(), o.orderId(), "REFUND_ONLY", "DEFECTIVE", List.<long[]>of(new long[] {item, 3}),
                imageAndVideo(o.buyer()), null, OrderTestData.key())
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("GNE-SUP-4222"));
        // không nhận được hàng: không cần ảnh / video
        createRefund(o.buyer(), o.orderId(), "REFUND_ONLY", "NOT_RECEIVED", List.<long[]>of(new long[] {item, 2}),
                List.of(), null, OrderTestData.key()).andExpect(status().isCreated());
        // vẫn còn nguyên đơn: lỗi trước đó không làm đổi trạng thái
        assertThat(orderStatus(o.orderId())).isEqualTo("RETURN_REQUESTED");
    }

    @Test
    void sameIdempotencyKeyReturnsTheSameRequest() throws Exception {
        One o = deliveredOrder("VNPAY", 80_000, 1);
        String key = OrderTestData.key();
        List<String> keys = imageAndVideo(o.buyer());
        long item = itemId(o.orderId());
        String a = json(createRefund(o.buyer(), o.orderId(), "REFUND_ONLY", "DEFECTIVE",
                List.<long[]>of(new long[] {item, 1}), keys, null, key).andExpect(status().isCreated()).andReturn(),
                "$.data.id");
        String b = json(createRefund(o.buyer(), o.orderId(), "REFUND_ONLY", "DEFECTIVE",
                List.<long[]>of(new long[] {item, 1}), keys, null, key).andExpect(status().isCreated()).andReturn(),
                "$.data.id");
        assertThat(b).isEqualTo(a);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refund_requests WHERE order_id = ?", Integer.class,
                o.orderId())).isEqualTo(1);
    }

    @Test
    void codOrderNeedsRefundAccountAndDisputesUnfundedEscrow() throws Exception {
        One o = deliveredOrder("COD", 150_000, 1);
        long item = itemId(o.orderId());
        createRefund(o.buyer(), o.orderId(), "RETURN_AND_REFUND", "WRONG_SIZE_COLOR",
                List.<long[]>of(new long[] {item, 1}), imageAndVideo(o.buyer()), null, OrderTestData.key())
                .andExpect(status().isUnprocessableEntity());
        var r = createRefund(o.buyer(), o.orderId(), "RETURN_AND_REFUND", "WRONG_SIZE_COLOR",
                List.<long[]>of(new long[] {item, 1}), imageAndVideo(o.buyer()), BANK, OrderTestData.key())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.refund_bank_masked").value("Vietcombank ••6712")).andReturn();
        long id = Long.parseLong(json(r, "$.data.id"));
        assertThat(escrowStatus(o.orderId())).isEqualTo("DISPUTED");
        assertThat((String) rr(id).get("refund_bank_snapshot_json")).doesNotContain("0071000006712");
    }

    @Test
    void otherUsersCannotSeeOrUseTheOrder() throws Exception {
        One o = deliveredOrder("VNPAY", 70_000, 1);
        long stranger = buyer();
        createRefund(stranger, o.orderId(), "REFUND_ONLY", "DEFECTIVE",
                List.<long[]>of(new long[] {itemId(o.orderId()), 1}), imageAndVideo(stranger), null, OrderTestData.key())
                .andExpect(status().isNotFound());
        long id = openRefund(o, "REFUND_ONLY", 1);
        mvc.perform(get("/api/v1/me/refund-requests/" + id).header(HttpHeaders.AUTHORIZATION, auth(stranger)))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("GNE-SUP-4041"));
    }
}
