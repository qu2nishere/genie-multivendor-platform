// Email giao dịch của đơn hàng: đặt hàng / hóa đơn điện tử, đơn mới cho shop, hủy / từ chối / tự hủy
// (UC-NOT-03, UC-ORD-07, UC-PAY-03, UC-LOG-16, UC-ORD-08, UC-ORD-10; plan 2026-12-06 C11 D7, D8, J05, J06)
package com.genie.order.order.application;

import com.genie.catalog.product.application.VariantFacade;
import com.genie.common.mail.MailFormat;
import com.genie.common.mail.MailTemplate;
import com.genie.notification.email.application.MailCommand;
import com.genie.notification.email.application.TransactionalMailer;
import com.genie.order.checkout.event.CheckoutCreatedEvent;
import com.genie.order.order.domain.Order;
import com.genie.order.order.domain.OrderRepository;
import com.genie.order.order.domain.OrderStatus;
import com.genie.common.domain.PaymentMethod;
import com.genie.order.order.event.HandoverOverdueEvent;
import com.genie.order.order.event.OrderPaidEvent;
import com.genie.order.order.event.OrderStatusChangedEvent;
import com.genie.order.reservation.event.CheckoutSessionExpiredEvent;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Nghe <b>đồng bộ</b> ({@code @EventListener}) — chạy trong transaction phát sự kiện để dòng outbox commit / rollback cùng
 * nghiệp vụ (C11 N1, D8); {@link TransactionalMailer} gửi sau commit trên luồng riêng. Đơn đọc qua JPA (tự flush thay đổi
 * chưa ghi của transaction), dòng hàng / tên shop đọc bằng SQL như {@code BuyerOrderQuery}. Mọi lỗi chỉ ghi log (N8).
 * <ul>
 *   <li>COD: {@link CheckoutCreatedEvent} → {@code ORDER_PLACED} cho khách + {@code NEW_ORDER_FOR_VENDOR} từng shop.</li>
 *   <li>VNPay / VietQR: {@link OrderPaidEvent} (từng đơn của phiên) → {@code ORDER_PLACED} một lần cho cả phiên (chống trùng
 *       theo phiên) + {@code NEW_ORDER_FOR_VENDOR} cho đơn đó. {@code OrderPaidEvent} nguồn COD (đối soát thu hộ) bỏ qua.</li>
 *   <li>Hủy: {@link OrderStatusChangedEvent} tới {@code CANCELLED / CANCELLED_BY_VENDOR / AUTO_CANCELLED}; phiên hết hạn
 *       thanh toán: {@link CheckoutSessionExpiredEvent} (bộ quét không đi qua {@code OrderLifecycleService}).</li>
 * </ul>
 */
@Component
public class OrderMailListener {

    private static final Logger log = LoggerFactory.getLogger(OrderMailListener.class);
    /** Shop phải xác nhận đơn trong 24 giờ (UC-LOG-16, API 12.2). */
    static final Duration CONFIRM_WITHIN = Duration.ofHours(24);
    private static final Set<String> CANCELLED = Set.of(OrderStatus.CANCELLED.name(),
            OrderStatus.CANCELLED_BY_VENDOR.name(), OrderStatus.AUTO_CANCELLED.name());

    private final OrderRepository orders;
    private final NamedParameterJdbcTemplate jdbc;
    private final VariantFacade variants;
    private final TransactionalMailer mailer;
    private final String webUrl;

    public OrderMailListener(OrderRepository orders, NamedParameterJdbcTemplate jdbc, VariantFacade variants,
                             TransactionalMailer mailer, @Value("${genie.web-url:http://localhost:4321}") String webUrl) {
        this.orders = orders;
        this.jdbc = jdbc;
        this.variants = variants;
        this.mailer = mailer;
        this.webUrl = webUrl;
    }

    // ===== Đặt hàng (J05) =====

    @EventListener
    public void onCheckoutCreated(CheckoutCreatedEvent e) {
        if (!PaymentMethod.COD.name().equals(e.paymentMethod())) {
            return;   // online: gửi khi thanh toán thành công
        }
        safely("ORDER_PLACED (COD) phiên " + e.sessionId(), () -> {
            List<Order> list = orders.findByCheckoutSessionIdOrderByIdAsc(e.sessionId());
            placed(e.userId(), e.sessionId(), list, PaymentMethod.COD.name(), false);
            list.forEach(o -> newOrderForVendor(o, PaymentMethod.COD.name()));
        });
    }

    @EventListener
    public void onOrderPaid(OrderPaidEvent e) {
        if (e.paymentMethod() == null || PaymentMethod.COD.name().equals(e.paymentMethod())) {
            return;   // COD: đã gửi lúc đặt; OrderPaidEvent COD = đối soát thu hộ
        }
        safely("ORDER_PLACED (online) đơn " + e.orderCode(), () -> {
            List<Order> list = e.checkoutSessionId() > 0 ? orders.findByCheckoutSessionIdOrderByIdAsc(e.checkoutSessionId())
                    : orders.findById(e.orderId()).map(List::of).orElse(List.of());
            placed(e.customerId(), e.checkoutSessionId() > 0 ? e.checkoutSessionId() : null, list, e.paymentMethod(), true);
            list.stream().filter(o -> o.getId() == e.orderId()).findFirst()
                    .ifPresent(o -> newOrderForVendor(o, e.paymentMethod()));
        });
    }

    private void placed(long customerId, Long sessionId, List<Order> list, String method, boolean paidOnline) {
        if (list.isEmpty()) {
            return;
        }
        Map<Long, String> shops = shopNames(list.stream().map(Order::getVendorId).toList());
        Map<Long, List<Map<String, Object>>> items = items(list.stream().map(Order::getId).toList());
        List<Map<String, Object>> orderVars = new ArrayList<>();
        long grand = 0;
        for (Order o : list) {
            Map<String, Object> ov = new LinkedHashMap<>();
            ov.put("code", o.getOrderCode());
            ov.put("shopName", shops.getOrDefault(o.getVendorId(), ""));
            ov.put("items", items.getOrDefault(o.getId(), List.of()));
            ov.put("subtotal", MailFormat.vnd(o.getSubTotal()));
            ov.put("shippingFee", MailFormat.vnd(o.getShippingFee()));
            long discount = money(o.getDiscountAmount()) + money(o.getPlatformDiscountAmount())
                    + money(o.getShippingDiscountAmount()) + money(o.getCoinDiscountAmount());
            ov.put("discount", discount > 0 ? MailFormat.vnd(discount) : "");
            ov.put("total", MailFormat.vnd(o.getGrandTotal()));
            orderVars.add(ov);
            grand += money(o.getGrandTotal());
        }
        Order first = list.get(0);
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("code", list.size() == 1 ? first.getOrderCode() : first.getOrderCode() + " +" + (list.size() - 1));
        vars.put("orderCodes", String.join(", ", list.stream().map(Order::getOrderCode).toList()));
        vars.put("paymentMethod", method);
        vars.put("paidOnline", paidOnline);
        vars.put("placedAt", MailFormat.dateTime(first.getCreatedAt()));
        vars.put("grandTotal", MailFormat.vnd(grand));
        vars.put("orders", orderVars);
        vars.put("orderUrl", list.size() == 1 ? webUrl + "/orders/" + first.getId() : webUrl + "/orders");
        mailer.queue(sessionId != null
                ? MailCommand.of(customerId, MailTemplate.ORDER_PLACED, vars, "CHECKOUT_SESSION", sessionId)
                : MailCommand.of(customerId, MailTemplate.ORDER_PLACED, vars, "ORDER", first.getId()));
    }

    private void newOrderForVendor(Order o, String method) {
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("storeName", shopNames(List.of(o.getVendorId())).getOrDefault(o.getVendorId(), ""));
        vars.put("code", o.getOrderCode());
        vars.put("total", MailFormat.vnd(o.getGrandTotal()));
        vars.put("paymentMethod", method);
        OffsetDateTime from = o.getPaymentConfirmedAt() != null ? o.getPaymentConfirmedAt() : o.getCreatedAt();
        vars.put("confirmBy", from == null ? "" : MailFormat.dateTime(from.plus(CONFIRM_WITHIN)));
        vars.put("items", items(List.of(o.getId())).getOrDefault(o.getId(), List.of()));
        vars.put("orderUrl", webUrl + "/seller/orders");
        mailer.queue(MailCommand.of(o.getVendorId(), MailTemplate.NEW_ORDER_FOR_VENDOR, vars, "ORDER", o.getId()));
    }

    // ===== Hủy / từ chối / tự hủy (J06) =====

    @EventListener
    public void onStatusChanged(OrderStatusChangedEvent e) {
        if (!CANCELLED.contains(e.to())) {
            return;
        }
        safely("ORDER_CANCELLED đơn " + e.orderCode(), () -> orders.findById(e.orderId()).ifPresent(o -> {
            String by = switch (e.to()) {
                case "CANCELLED_BY_VENDOR" -> "SYSTEM".equals(e.actor()) ? "SHOP_LATE" : "SHOP";
                case "AUTO_CANCELLED" -> "SYSTEM";
                default -> "VENDOR".equals(e.actor()) ? "SHOP" : "SYSTEM".equals(e.actor()) ? "SYSTEM" : "CUSTOMER";
            };
            cancelled(o, by, e.reason());
        }));
    }

    @EventListener
    public void onSessionExpired(CheckoutSessionExpiredEvent e) {
        safely("ORDER_CANCELLED phiên hết hạn " + e.sessionId(), () -> {
            for (Order o : orders.findAllById(e.orderIds())) {
                cancelled(o, "SYSTEM", "PAYMENT_TIMEOUT");
            }
        });
    }

    private void cancelled(Order o, String by, String reasonCode) {
        String code = reasonCode != null ? reasonCode : o.getCancelReason();
        boolean late = OrderLifecycleService.HANDOVER_TIMEOUT.equals(code);   // câu mở đầu của thư đã nói lý do
        String reason = late ? "" : CancelReasonLabels.describe(code, o.getCancelNote());
        boolean paidOnline = o.getPaymentMethod() != PaymentMethod.COD && o.getPaymentConfirmedAt() != null;
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("code", o.getOrderCode());
        vars.put("cancelledBy", by);
        vars.put("reason", reason);
        vars.put("refundAmount", paidOnline ? MailFormat.vnd(o.getGrandTotal()) : "");
        int coins = o.getCoinUsedCount() == null ? 0 : o.getCoinUsedCount();
        vars.put("refundCoins", coins > 0 ? String.format("%,d", coins).replace(',', '.') : "");
        vars.put("voucherRestored", money(o.getDiscountAmount()) > 0);
        vars.put("forShop", false);
        vars.put("orderUrl", webUrl + "/orders/" + o.getId());
        mailer.queue(MailCommand.of(o.getCustomerId(), MailTemplate.ORDER_CANCELLED, vars, "ORDER", o.getId()));
        boolean shopKnew = o.getPaymentMethod() == PaymentMethod.COD || paidOnline;   // shop đã nhận thư đơn mới
        if (("CUSTOMER".equals(by) || late) && shopKnew) {   // khách hủy đơn đã chốt → báo shop không cần chuẩn bị nữa (C11 mục 5)
            Map<String, Object> shopVars = new LinkedHashMap<>(vars);
            shopVars.put("forShop", true);
            shopVars.put("orderUrl", webUrl + "/seller/orders");
            mailer.queue(MailCommand.of(o.getVendorId(), MailTemplate.ORDER_CANCELLED, shopVars, "ORDER", o.getId()));
        }
    }

    // ===== Shop trễ bàn giao (policy 10.7) =====

    @EventListener
    public void onHandoverOverdue(HandoverOverdueEvent e) {
        safely("ORDER_HANDOVER_LATE đơn " + e.orderId(), () -> orders.findById(e.orderId()).ifPresent(o -> {
            Map<String, Object> vars = new LinkedHashMap<>();
            vars.put("code", o.getOrderCode());
            vars.put("shopName", shopNames(List.of(o.getVendorId())).getOrDefault(o.getVendorId(), ""));
            vars.put("finalNotice", e.finalNotice());
            vars.put("cancelAt", MailFormat.dateTime(e.cancelAt()));
            vars.put("paidOnline", !OrderLifecycleService.isCod(o));
            vars.put("forShop", false);
            vars.put("orderUrl", webUrl + "/orders/" + o.getId());
            mailer.queue(MailCommand.of(o.getCustomerId(), MailTemplate.ORDER_HANDOVER_LATE, vars, "ORDER", o.getId()));
            Map<String, Object> shopVars = new LinkedHashMap<>(vars);
            shopVars.put("forShop", true);
            shopVars.put("orderUrl", webUrl + "/seller/orders?tab=TO_PREPARE");
            mailer.queue(MailCommand.of(o.getVendorId(), MailTemplate.ORDER_HANDOVER_LATE, shopVars, "ORDER", o.getId()));
        }));
    }

    // ===== đọc dữ liệu =====

    private Map<Long, String> shopNames(Collection<Long> vendorUserIds) {
        Map<Long, String> out = new HashMap<>();
        jdbc.query("SELECT user_id, shop_name FROM vendor_profiles WHERE user_id IN (:ids)",
                new MapSqlParameterSource("ids", vendorUserIds),
                rs -> {
                    out.put(rs.getLong("user_id"), rs.getString("shop_name"));
                });
        return out;
    }

    private Map<Long, List<Map<String, Object>>> items(Collection<Long> orderIds) {
        record Line(long orderId, long variantId, String name, String variantName, int quantity, BigDecimal lineTotal) {
        }
        List<Line> lines = jdbc.query("""
                SELECT order_id, product_variant_id, product_name_snapshot, variant_name_snapshot, quantity, line_total
                FROM order_items WHERE order_id IN (:ids) ORDER BY order_id, id""",
                new MapSqlParameterSource("ids", orderIds),
                (rs, i) -> new Line(rs.getLong("order_id"), rs.getLong("product_variant_id"),
                        rs.getString("product_name_snapshot"), rs.getString("variant_name_snapshot"),
                        rs.getInt("quantity"), rs.getBigDecimal("line_total")));
        Map<Long, VariantFacade.VariantLine> info = variants.lines(lines.stream().map(Line::variantId).toList());
        Map<Long, List<Map<String, Object>>> out = new LinkedHashMap<>();
        for (Line l : lines) {
            VariantFacade.VariantLine v = info.get(l.variantId());
            Map<String, Object> it = new LinkedHashMap<>();
            it.put("name", l.name() != null ? l.name() : v == null ? "" : v.productName());
            it.put("variant", l.variantName() == null ? "" : l.variantName());
            it.put("quantity", l.quantity());
            it.put("total", MailFormat.vnd(l.lineTotal()));
            out.computeIfAbsent(l.orderId(), k -> new ArrayList<>()).add(it);
        }
        return out;
    }

    private static long money(BigDecimal v) {
        return v == null ? 0 : v.setScale(0, java.math.RoundingMode.HALF_UP).longValue();
    }

    private static void safely(String what, Runnable task) {
        try {
            task.run();
        } catch (RuntimeException ex) {
            log.warn("Không xếp được email {}: {}", what, ex.toString());
        }
    }
}
