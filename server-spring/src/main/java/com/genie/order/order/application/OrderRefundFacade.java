// Dữ liệu đơn cho chuỗi trả hàng (UC-SUP-01…04; plan C8 D1, D3) — support đọc qua đây, không chạm order..domain
package com.genie.order.order.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Ảnh chụp đơn + dòng hàng (số liệu đã chốt lúc đặt — C2): {@code gross} = tiền hàng sau voucher shop, phân bổ voucher sàn /
 * Điểm theo dòng, hoa hồng dòng. Đọc bằng SQL (không nạp entity) — người gọi khóa đơn qua {@link OrderReturnService}.
 */
@Component
public class OrderRefundFacade {

    public record Item(long id, long variantId, String productName, String sku, int quantity, long lineTotal,
                       long shopDiscount, long platformDiscount, long coinDiscount, long gross, long commission) {
    }

    public record Snapshot(long id, String code, long customerId, long vendorUserId, String status, String paymentMethod,
                           Long checkoutSessionId, OffsetDateTime deliveredAt, long grandTotal, long refundedAmount,
                           long shippingFee, long shippingDiscount, List<Item> items) {

        /** Tiền khách đã trả còn nằm ở đơn. */
        public long netPaid() {
            return grandTotal - refundedAmount;
        }

        public boolean cod() {
            return "COD".equals(paymentMethod);
        }

        public Optional<Item> item(long orderItemId) {
            return items.stream().filter(i -> i.id() == orderItemId).findFirst();
        }
    }

    private final JdbcTemplate jdbc;
    private final SellerShipments shipments;

    public OrderRefundFacade(JdbcTemplate jdbc, SellerShipments shipments) {
        this.jdbc = jdbc;
        this.shipments = shipments;
    }

    /** Hạn trả hàng kể từ lúc giao (7 ngày — cùng luật nút {@code REQUEST_RETURN} của C5). */
    public Duration returnWindow() {
        return OrderActions.RETURN_WINDOW;
    }

    public Optional<Snapshot> find(long orderId) {
        List<Snapshot> rows = jdbc.query("""
                SELECT id, order_code, customer_id, vendor_id, status, payment_method, checkout_session_id, delivered_at,
                       grand_total, refunded_amount, shipping_fee, shipping_discount_amount
                FROM orders WHERE id = ?""", (rs, n) -> new Snapshot(rs.getLong("id"), rs.getString("order_code"),
                rs.getLong("customer_id"), rs.getLong("vendor_id"), rs.getString("status"),
                rs.getString("payment_method"), rs.getObject("checkout_session_id", Long.class),
                rs.getObject("delivered_at", OffsetDateTime.class), money(rs, "grand_total"),
                money(rs, "refunded_amount"), money(rs, "shipping_fee"), money(rs, "shipping_discount_amount"),
                List.of()), orderId);
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        Snapshot s = rows.getFirst();
        List<Item> items = jdbc.query("""
                SELECT id, product_variant_id, product_name_snapshot, sku_snapshot, quantity, line_total, shop_discount,
                       platform_discount, coin_discount, gross_amount, commission_amount
                FROM order_items WHERE order_id = ? ORDER BY id""", (rs, n) -> new Item(rs.getLong("id"),
                rs.getLong("product_variant_id"), rs.getString("product_name_snapshot"), rs.getString("sku_snapshot"),
                rs.getInt("quantity"), money(rs, "line_total"), money(rs, "shop_discount"),
                money(rs, "platform_discount"), money(rs, "coin_discount"), money(rs, "gross_amount"),
                money(rs, "commission_amount")), orderId);
        return Optional.of(new Snapshot(s.id(), s.code(), s.customerId(), s.vendorUserId(), s.status(),
                s.paymentMethod(), s.checkoutSessionId(), s.deliveredAt(), s.grandTotal(), s.refundedAmount(),
                s.shippingFee(), s.shippingDiscount(), items));
    }

    /** Kiện hàng chiều về (D7) — dùng với {@code ShipmentFacade.createReturn}. */
    public com.genie.shipping.carrier.application.CarrierGateway.Parcel returnParcel(long orderId) {
        return shipments.returnParcel(orderId);
    }

    private static long money(ResultSet rs, String col) throws SQLException {
        BigDecimal v = rs.getBigDecimal(col);
        return v == null ? 0 : v.setScale(0, RoundingMode.HALF_UP).longValueExact();
    }
}
