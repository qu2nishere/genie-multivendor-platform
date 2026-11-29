// Cửa của module order cho module payment (UC-PAY-01, 03, 05; plan C3 D4, N2) — payment → order, order KHÔNG import payment
package com.genie.order.checkout.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.order.checkout.domain.CheckoutSession;
import com.genie.order.checkout.domain.CheckoutSessionRepository;
import com.genie.order.order.domain.Order;
import com.genie.order.order.domain.OrderItemRepository;
import com.genie.order.order.domain.OrderRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@code ModuleBoundaryTest} chỉ cho module khác chạm {@code order..application} — facade này trả DTO thuần
 * ({@link OrderMoney}), không lộ entity {@code Order}.
 */
@Component
public class OrderPaymentFacade {

    private final OrderRepository orders;
    private final OrderItemRepository items;
    private final CheckoutSessionRepository sessions;
    private final ObjectMapper json;

    public OrderPaymentFacade(OrderRepository orders, OrderItemRepository items, CheckoutSessionRepository sessions,
                              ObjectMapper json) {
        this.orders = orders;
        this.items = items;
        this.sessions = sessions;
        this.json = json;
    }

    /** Số tiền của các đơn con (giữ thứ tự id tăng dần). */
    @Transactional(readOnly = true)
    public List<OrderMoney> moneyOf(Collection<Long> orderIds) {
        if (orderIds.isEmpty()) {
            return List.of();
        }
        List<Order> list = orders.findAllById(orderIds).stream()
                .sorted((a, b) -> Long.compare(a.getId(), b.getId())).toList();
        Map<Long, long[]> sums = new HashMap<>();
        for (Object[] row : items.sumGrossAndCommission(orderIds)) {
            sums.put(((Number) row[0]).longValue(),
                    new long[] {money((BigDecimal) row[1]), money((BigDecimal) row[2])});
        }
        Map<Long, Map<Long, Long>> subsidyBySession = new HashMap<>();
        List<OrderMoney> out = new ArrayList<>();
        for (Order o : list) {
            long[] s = sums.getOrDefault(o.getId(), new long[] {0, 0});
            long subsidy = o.getCheckoutSessionId() == null ? 0
                    : subsidyBySession.computeIfAbsent(o.getCheckoutSessionId(), this::shopSubsidies)
                    .getOrDefault(o.getVendorId(), 0L);
            out.add(new OrderMoney(o.getId(), o.getOrderCode(), o.getVendorId(), o.getCustomerId(),
                    o.getCheckoutSessionId() == null ? 0 : o.getCheckoutSessionId(),
                    o.getPaymentMethod() == null ? null : o.getPaymentMethod().name(), money(o.getGrandTotal()),
                    money(o.getSubTotal()), money(o.getShippingFee()), money(o.getDiscountAmount()),
                    money(o.getPlatformDiscountAmount()), money(o.getShippingDiscountAmount()),
                    money(o.getCoinDiscountAmount()), s[0], s[1], subsidy));
        }
        return out;
    }

    /** Số tiền các đơn con của một phiên. */
    @Transactional(readOnly = true)
    public List<OrderMoney> moneyOfSession(long sessionId) {
        return moneyOf(orders.findByCheckoutSessionIdOrderByIdAsc(sessionId).stream().map(Order::getId).toList());
    }

    /** {@code vendor_id → phí ship shop tự chịu} từ ảnh chụp phiên (C3 D12; phiên cũ không có khối {@code shops} → rỗng). */
    private Map<Long, Long> shopSubsidies(long sessionId) {
        Map<Long, Long> out = new HashMap<>();
        CheckoutSession s = sessions.findById(sessionId).orElse(null);
        if (s == null || s.getCartSnapshotJson() == null) {
            return out;
        }
        try {
            JsonNode shops = json.readTree(s.getCartSnapshotJson()).path("shops");
            for (JsonNode n : shops) {
                if (n.path("free_by_shop").asBoolean(false)) {
                    long subsidy = n.path("base_shipping_fee").asLong(0) - n.path("shipping_fee").asLong(0);
                    out.put(n.path("vendor_id").asLong(), Math.max(0, subsidy));
                }
            }
        } catch (Exception e) {
            // ảnh chụp hỏng → coi như shop không chịu ship (ký quỹ vẫn cân — chỉ thiếu phần trừ của shop)
        }
        return out;
    }

    static long money(BigDecimal v) {
        return v == null ? 0 : v.setScale(0, RoundingMode.HALF_UP).longValueExact();
    }
}
