package com.genie.promotion.stacking.application;

import com.genie.order.checkout.application.CheckoutCompensation;
import com.genie.promotion.coin.application.CoinCheckoutService;
import com.genie.promotion.flashsale.application.FlashSaleSlots;
import com.genie.promotion.voucher.domain.Voucher;
import com.genie.promotion.voucher.domain.VoucherRepository;
import com.genie.promotion.voucher.domain.VoucherUsage;
import com.genie.promotion.voucher.domain.VoucherUsageRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cài cổng {@link CheckoutCompensation} (UC-PRO-04, PRO-06, PRO-10, UC-ORD-08, UC-ORD-10; plan C6 D10, N6) — chạy TRONG
 * transaction hủy phiên / hủy đơn của {@code order}:
 * <ul>
 *   <li>Phiên hết hạn / khách hủy nhóm đơn → hoàn mọi lượt voucher của phiên, Điểm của từng đơn con, nhả suất Flash Sale.</li>
 *   <li>Một đơn con bị hủy → hoàn voucher shop của đơn đó + Điểm theo {@code orders.coin_used_count} + suất Flash Sale của
 *       đơn; voucher sàn / freeship chỉ hoàn khi <b>mọi</b> đơn con của phiên đã hủy.</li>
 * </ul>
 * Idempotent: lượt voucher hoàn bằng cách XÓA dòng {@code voucher_usages} (gọi lại không còn gì để hoàn); Điểm hoàn theo
 * {@code reference_id} riêng của đơn; suất Flash Sale đổi trạng thái có điều kiện. Số tiền giảm đọc từ {@code order_discounts}
 * (read-model — không import entity của {@code order}).
 */
@Component
public class PromotionCompensation implements CheckoutCompensation {

    static final Set<String> CANCELLED = Set.of("CANCELLED", "CANCELLED_BY_VENDOR", "AUTO_CANCELLED");

    private final NamedParameterJdbcTemplate jdbc;
    private final VoucherRepository vouchers;
    private final VoucherLocks locks;
    private final VoucherUsageRepository usages;
    private final CoinCheckoutService coins;
    private final FlashSaleSlots flashSales;
    private final Clock clock;

    public PromotionCompensation(NamedParameterJdbcTemplate jdbc, VoucherRepository vouchers, VoucherLocks locks,
                                 VoucherUsageRepository usages, CoinCheckoutService coins, FlashSaleSlots flashSales,
                                 Clock clock) {
        this.jdbc = jdbc;
        this.vouchers = vouchers;
        this.locks = locks;
        this.usages = usages;
        this.coins = coins;
        this.flashSales = flashSales;
        this.clock = clock;
    }

    /** Một đơn con nhìn từ phía khuyến mãi. */
    record OrderRow(long id, String code, long customerId, Long sessionId, int coinUsed, String status) {
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void onExpired(long sessionId, long userId, List<Long> orderIds) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        restore(usages.findByCheckoutSessionIdOrderByIdAsc(sessionId), sessionOrderIds(sessionId));
        for (OrderRow o : ordersOfSession(sessionId)) {
            coins.refundOrder(o.customerId(), sessionId, o.id(), o.code(), o.coinUsed(), now);
        }
        flashSales.releaseSession(sessionId);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void onOrderCancelled(Long sessionId, long userId, long orderId) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        OrderRow order = order(orderId);
        if (order == null) {
            return;
        }
        Long sid = sessionId != null ? sessionId : order.sessionId();
        if (sid != null) {
            List<VoucherUsage> all = usages.findByCheckoutSessionIdOrderByIdAsc(sid);
            List<VoucherUsage> mine = all.stream().filter(u -> u.getOrderId() != null && u.getOrderId() == orderId).toList();
            restore(mine, List.of(orderId));
            List<OrderRow> siblings = ordersOfSession(sid);
            // Đơn vừa hủy có thể chưa flush xuống CSDL (JPA của order) → coi như đã hủy
            boolean allCancelled = siblings.stream().allMatch(o -> o.id() == orderId || CANCELLED.contains(o.status()));
            if (allCancelled) {
                restore(all.stream().filter(u -> u.getOrderId() == null).toList(),
                        siblings.stream().map(OrderRow::id).toList());
            }
            coins.refundOrder(order.customerId(), sid, orderId, order.code(), order.coinUsed(), now);
        }
        flashSales.releaseOrder(orderId);
    }

    /** Hoàn lượt + tiền đã giảm của các {@code usages} (tiền = Σ {@code order_discounts} của mã trên {@code orderIds}). */
    private void restore(List<VoucherUsage> list, List<Long> orderIds) {
        if (list.isEmpty()) {
            return;
        }
        Map<Long, Long> amounts = discountsByVoucher(orderIds);
        Set<Long> ids = new TreeSet<>();
        list.forEach(u -> ids.add(u.getVoucherId()));
        Map<Long, Voucher> locked = locks.lock(ids);
        for (VoucherUsage u : list) {
            Voucher v = locked.get(u.getVoucherId());
            if (v != null) {
                v.restore(BigDecimal.valueOf(amounts.getOrDefault(v.getId(), 0L)));
                vouchers.save(v);
            }
            usages.delete(u);
        }
        usages.flush();
    }

    private Map<Long, Long> discountsByVoucher(List<Long> orderIds) {
        Map<Long, Long> out = new HashMap<>();
        if (orderIds.isEmpty()) {
            return out;
        }
        jdbc.query("""
                SELECT voucher_id, coalesce(sum(discount_amount), 0) AS amount FROM order_discounts
                WHERE order_id IN (:ids) AND voucher_id IS NOT NULL GROUP BY voucher_id""",
                new MapSqlParameterSource("ids", orderIds),
                rs -> { out.put(rs.getLong("voucher_id"), rs.getBigDecimal("amount").longValue()); });
        return out;
    }

    private List<Long> sessionOrderIds(long sessionId) {
        return ordersOfSession(sessionId).stream().map(OrderRow::id).toList();
    }

    private List<OrderRow> ordersOfSession(long sessionId) {
        return new ArrayList<>(jdbc.query("""
                SELECT id, order_code, customer_id, checkout_session_id, coin_used_count, status FROM orders
                WHERE checkout_session_id = :sid ORDER BY id""", new MapSqlParameterSource("sid", sessionId),
                (rs, n) -> row(rs)));
    }

    private OrderRow order(long orderId) {
        List<OrderRow> r = jdbc.query("""
                SELECT id, order_code, customer_id, checkout_session_id, coin_used_count, status FROM orders
                WHERE id = :id""", new MapSqlParameterSource("id", orderId), (rs, n) -> row(rs));
        return r.isEmpty() ? null : r.get(0);
    }

    private static OrderRow row(java.sql.ResultSet rs) throws java.sql.SQLException {
        long sid = rs.getLong("checkout_session_id");
        return new OrderRow(rs.getLong("id"), rs.getString("order_code"), rs.getLong("customer_id"),
                rs.wasNull() ? null : sid, rs.getInt("coin_used_count"), rs.getString("status"));
    }
}
