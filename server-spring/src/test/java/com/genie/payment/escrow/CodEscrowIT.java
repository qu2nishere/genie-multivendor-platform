package com.genie.payment.escrow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.genie.order.checkout.CheckoutTestSupport;
import com.genie.support.OrderTestData.Sku;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** UC-PAY-05 — đơn COD có ký quỹ PENDING_FUNDING ngay khi đặt, đúng số; online chưa có (plan C3 D11, E04.05). */
class CodEscrowIT extends CheckoutTestSupport {

    @Test
    void codCheckoutOpensOnePendingEscrowPerShop() throws Exception {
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

        long session = Long.parseLong(json(place(u, addr, "COD", la, lb).andExpect(status().isCreated()).andReturn(),
                "$.data.id"));

        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT e.vendor_id, e.status, e.funding_source, e.gross_amount, e.commission_fee, e.net_amount,
                       e.platform_shipping_fee, e.gateway_funded_amount, e.cod_funded_amount
                FROM escrow_ledgers e JOIN orders o ON o.id = e.order_id
                WHERE o.checkout_session_id = ? ORDER BY o.id""", session);
        assertThat(rows).hasSize(2);
        Map<String, Object> ea = rows.stream().filter(r -> ((Number) r.get("vendor_id")).longValue() == shopA)
                .findFirst().orElseThrow();
        assertThat(ea.get("status")).isEqualTo("PENDING_FUNDING");
        assertThat(ea.get("funding_source")).isEqualTo("COD_CASH");
        assertThat((BigDecimal) ea.get("gross_amount")).isEqualByComparingTo("400000");
        assertThat((BigDecimal) ea.get("commission_fee")).isEqualByComparingTo("20000");   // 5% mặc định
        assertThat((BigDecimal) ea.get("net_amount")).isEqualByComparingTo("380000");
        assertThat((BigDecimal) ea.get("gateway_funded_amount")).isEqualByComparingTo("0");
        assertThat((BigDecimal) ea.get("cod_funded_amount")).isEqualByComparingTo("0");
        // COD chưa có tiền thật → chưa ghi sổ cái
        assertThat(jdbc.queryForObject("SELECT count(*) FROM financial_ledger l JOIN orders o ON o.id = l.order_id "
                + "WHERE o.checkout_session_id = ?", Integer.class, session)).isZero();
    }

    @Test
    void onlineCheckoutHasNoEscrowUntilPaid() throws Exception {
        long u = buyer();
        long addr = data.address(u, 79, "26740", true);
        long shop = data.shop();
        data.pickup(shop, 79, "26740");
        Sku a = data.sku(shop, 100_000, 10);
        long line = addLine(u, a.variantId(), 1);

        long session = Long.parseLong(json(place(u, addr, "VNPAY", line).andExpect(status().isCreated()).andReturn(),
                "$.data.id"));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM escrow_ledgers e JOIN orders o ON o.id = e.order_id "
                + "WHERE o.checkout_session_id = ?", Integer.class, session)).isZero();
    }
}
