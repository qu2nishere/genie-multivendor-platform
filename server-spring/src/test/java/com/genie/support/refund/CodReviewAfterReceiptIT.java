package com.genie.support.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Khách COD bấm "Đã nhận hàng" là đánh giá được ngay, không đợi sàn đối soát (plan 2026-12-23 N06, bảng 3.6). Hai ca tiền so
 * đơn có đánh giá với đơn giống hệt nhưng không đánh giá: ký quỹ, sổ cái, ví shop phải bằng nhau.
 */
class CodReviewAfterReceiptIT extends RefundTestSupport {

    private ResultActions review(One o) throws Exception {
        return mvc.perform(post("/api/v1/me/reviews").header(HttpHeaders.AUTHORIZATION, auth(o.buyer()))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"order_item_id\":" + itemId(o.orderId()) + ",\"rating\":5,\"content\":\"Hàng tốt\"}"));
    }

    private void expectReviewButton(One o, boolean shown) throws Exception {
        orderDetail(o.buyer(), o.orderId()).andExpect(status().isOk()).andExpect(jsonPath("$.data.allowed_actions",
                shown ? Matchers.hasItem("REVIEW") : Matchers.not(Matchers.hasItem("REVIEW"))));
    }

    private void rejected(One o) throws Exception {
        expectReviewButton(o, false);
        review(o).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("GNE-SOC-4092"));
    }

    // ===== Bốn dòng của bảng 3.6 — nút và API luôn cùng câu trả lời =====

    @Test
    void codOrderCanBeReviewedRightAfterTheBuyerConfirms() throws Exception {
        One o = deliveredOrder("COD", 120_000, 1);
        rejected(o);   // đã giao, khách chưa bấm

        confirmReceipt(o.buyer(), o.orderId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DELIVERED"));
        expectReviewButton(o, true);
        review(o).andExpect(status().isCreated());

        expectReviewButton(o, false);
        review(o).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("GNE-SOC-4091"));
        orderDetail(o.buyer(), o.orderId()).andExpect(jsonPath("$.data.is_reviewed").value(true));
    }

    @Test
    void completedOrderCanBeReviewedAsBefore() throws Exception {
        One o = deliveredOrder("VNPAY", 121_000, 1);
        confirmReceipt(o.buyer(), o.orderId()).andExpect(jsonPath("$.data.status").value("COMPLETED"));
        expectReviewButton(o, true);
        review(o).andExpect(status().isCreated());
    }

    @Test
    void openReturnBlocksTheReviewUntilItIsClosed() throws Exception {
        One o = deliveredOrder("COD", 122_000, 1);
        confirmReceipt(o.buyer(), o.orderId()).andExpect(status().isOk());
        long refund = openRefund(o, "REFUND_ONLY", 1);
        rejected(o);

        seller(o.vendor(), refund, "reject", "{\"reason\":\"Không lỗi\"}").andExpect(status().isOk());
        rejected(o);   // shop từ chối, khách còn quyền khiếu nại → vẫn đang mở
        me(o.buyer(), refund, "accept-rejection", null).andExpect(status().isOk());
        expectReviewButton(o, true);
        review(o).andExpect(status().isCreated());
    }

    @Test
    void cancelledAndRefundedOrdersCannotBeReviewed() throws Exception {
        One cancelled = cod(123_000);
        jdbc.update("UPDATE orders SET status = 'CANCELLED', cancelled_at = now() WHERE id = ?", cancelled.orderId());
        rejected(cancelled);

        One refunded = deliveredOrder("VNPAY", 124_000, 1);
        long id = openRefund(refunded, "REFUND_ONLY", 1);
        seller(refunded.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
        assertThat(orderStatus(refunded.orderId())).isEqualTo("REFUNDED");
        rejected(refunded);
    }

    // ===== Tiền không đổi =====

    /** Trạng thái đơn, ký quỹ, ví shop, Điểm của khách và phát sinh từng tài khoản sổ cái. */
    private Map<String, Object> money(One o) {
        Map<String, Object> out = new TreeMap<>(jdbc.queryForMap("""
                SELECT o.status AS order_status, o.funding_status, e.status AS escrow, e.net_amount, e.refunded_amount,
                       e.cod_funded_amount, coalesce((SELECT balance FROM user_coins WHERE user_id = o.customer_id), 0) AS coins
                FROM orders o JOIN escrow_ledgers e ON e.order_id = o.id WHERE o.id = ?""", o.orderId()));
        out.put("wallet", wallet(o.vendor()));
        List<Map<String, Object>> lines = jdbc.queryForList("""
                SELECT event_type || ':' || account AS k, sum(debit) AS d, sum(credit) AS c
                FROM financial_ledger WHERE order_id = ? GROUP BY 1""", o.orderId());
        lines.forEach(l -> out.put("ledger " + l.get("k"), l.get("d") + "/" + l.get("c")));
        BigDecimal debit = lines.stream().map(l -> (BigDecimal) l.get("d")).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal credit = lines.stream().map(l -> (BigDecimal) l.get("c")).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(debit).isEqualByComparingTo(credit).isPositive();
        return out;
    }

    private One confirmed(boolean reviewed) throws Exception {
        One o = deliveredOrder("COD", 170_000, 2);
        confirmReceipt(o.buyer(), o.orderId()).andExpect(status().isOk());
        if (reviewed) {
            review(o).andExpect(status().isCreated());
        }
        return o;
    }

    @Test
    void remittanceAfterReviewMovesTheSameMoney() throws Exception {
        One plain = confirmed(false);
        One reviewed = confirmed(true);
        remit(plain.orderId());
        remit(reviewed.orderId());
        assertThat(money(reviewed)).isEqualTo(money(plain)).containsEntry("escrow", "RELEASED");
    }

    @Test
    void returnAfterReviewMovesTheSameMoney() throws Exception {
        One plain = confirmed(false);
        One reviewed = confirmed(true);
        for (One o : List.of(plain, reviewed)) {
            long id = openRefund(o, "REFUND_ONLY", 1);
            seller(o.vendor(), id, "approve", "{\"resolution\":\"APPROVE_REFUND_ONLY\"}").andExpect(status().isOk());
            remit(o.orderId());
            long transfer = ((Number) paymentRefund(id).get("id")).longValue();
            admin(staffToken("HANDLE_DISPUTE"), "/refunds/" + transfer + "/mark-transferred", null)
                    .andExpect(status().isOk());
            assertThat(rrStatus(id)).isEqualTo("REFUNDED");
        }
        assertThat(money(reviewed)).isEqualTo(money(plain));
    }
}
