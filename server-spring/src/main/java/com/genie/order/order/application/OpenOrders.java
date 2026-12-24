package com.genie.order.order.application;

import com.genie.catalog.product.application.VariantFacade;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Truy vấn "còn đơn chưa kết thúc" dùng chung cho hai cổng chặn xóa (plan C2 D14): tài khoản (UC-AUTH-10) và sản phẩm
 * (UC-CAT-12 của C1). Đơn kết thúc = {@link #TERMINAL}; phiên checkout còn mở luôn có đơn con {@code PENDING_PAYMENT} nên
 * kiểm đơn là đủ.
 */
@Component
public class OpenOrders {

    /** Trạng thái kết thúc của đơn con (Document_Vi 3.4.2). */
    static final String TERMINAL = "'COMPLETED', 'CANCELLED', 'CANCELLED_BY_VENDOR', 'AUTO_CANCELLED', 'REFUNDED'";

    private static final String AWAITING_HANDOVER = "((status = 'PENDING_PAYMENT' AND payment_method = 'COD') "
            + "OR (status = 'PAID' AND delivered_at IS NULL) OR status IN ('CONFIRMED', 'PREPARING'))";

    private final JdbcTemplate jdbc;
    private final VariantFacade variants;

    public OpenOrders(JdbcTemplate jdbc, VariantFacade variants) {
        this.jdbc = jdbc;
        this.variants = variants;
    }

    /** Mã đơn còn mở mà người dùng là người mua hoặc chủ shop (tối đa 20, mới trước). */
    public List<String> codesOf(long userId) {
        return jdbc.queryForList("SELECT order_code FROM orders WHERE (customer_id = ? OR vendor_id = ?) AND status NOT IN ("
                + TERMINAL + ") ORDER BY id DESC LIMIT 20", String.class, userId, userId);
    }

    /**
     * Đơn của shop chưa bàn giao vận chuyển — chặn bật chế độ nghỉ (UC-VND-19; plan C10 D1): tab "Chờ xác nhận" (COD
     * {@code PENDING_PAYMENT}, online {@code PAID} chưa giao) + "Chờ đóng gói" ({@code CONFIRMED}, {@code PREPARING}).
     */
    public List<String> awaitingHandoverOf(long vendorUserId) {
        return jdbc.queryForList("SELECT order_code FROM orders WHERE vendor_id = ? AND " + AWAITING_HANDOVER
                + " ORDER BY id DESC LIMIT 20", String.class, vendorUserId);
    }

    /** Đơn chưa bàn giao của shop — báo khách khi shop bị đình chỉ (plan 2026-12-24 SL01.06). */
    public record WaitingOrder(long id, String code, long customerId) {
    }

    /** Một lô đơn chưa bàn giao có {@code id > afterId}, tăng dần theo id. */
    public List<WaitingOrder> awaitingHandoverPage(long vendorUserId, long afterId, int limit) {
        return jdbc.query("SELECT id, order_code, customer_id FROM orders WHERE vendor_id = ? AND id > ? AND "
                + AWAITING_HANDOVER + " ORDER BY id LIMIT ?",
                (rs, n) -> new WaitingOrder(rs.getLong(1), rs.getString(2), rs.getLong(3)), vendorUserId, afterId, limit);
    }

    /** Còn đơn mở chứa biến thể (kể cả đã bỏ) của sản phẩm. */
    public boolean containsProduct(long productId) {
        List<Long> ids = variants.variantIdsOf(productId);
        if (ids.isEmpty()) {
            return false;
        }
        Boolean open = jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM order_items oi JOIN orders o ON o.id = oi.order_id "
                + "WHERE oi.product_variant_id = ANY (CAST(? AS bigint[])) AND o.status NOT IN (" + TERMINAL + "))",
                Boolean.class, VariantFacade.pgArray(ids.toArray(Long[]::new)));
        return Boolean.TRUE.equals(open);
    }
}
