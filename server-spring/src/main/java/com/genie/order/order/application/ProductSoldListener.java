// Số đã bán của sản phẩm tăng khi đơn hoàn thành (ENTITY Product.sold — chỉ đơn COMPLETED, đã trừ phần hoàn tiền)
package com.genie.order.order.application;

import com.genie.catalog.product.application.VariantFacade;
import com.genie.order.order.event.OrderCompletedEvent;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sau khi giao dịch hoàn tất đơn đã commit: mỗi dòng đơn cộng {@code quantity − Σ số lượng đã hoàn tiền} vào
 * {@code products.sold} qua {@link VariantFacade#addSold}. Đơn chỉ hoàn thành một lần (máy trạng thái) nên không cộng trùng.
 * Lỗi chỉ ghi log — không ảnh hưởng đơn / giải ngân.
 */
@Component
public class ProductSoldListener {

    private static final Logger log = LoggerFactory.getLogger(ProductSoldListener.class);

    private final JdbcTemplate jdbc;
    private final VariantFacade variants;

    public ProductSoldListener(JdbcTemplate jdbc, VariantFacade variants) {
        this.jdbc = jdbc;
        this.variants = variants;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void completed(OrderCompletedEvent event) {
        try {
            Map<Long, Integer> sold = new LinkedHashMap<>();
            jdbc.query("""
                    SELECT oi.product_variant_id,
                           oi.quantity - COALESCE((SELECT SUM(ri.quantity) FROM refund_request_items ri
                                                   JOIN refund_requests r ON r.id = ri.refund_request_id
                                                   WHERE ri.order_item_id = oi.id AND r.status = 'REFUNDED'), 0) AS qty
                    FROM order_items oi WHERE oi.order_id = ?
                    """, rs -> {
                        sold.merge(rs.getLong(1), rs.getInt(2), Integer::sum);
                    }, event.orderId());
            variants.addSold(sold);
        } catch (RuntimeException e) {
            log.error("Không cộng được số đã bán cho đơn {}: {}", event.orderCode(), e.toString());
        }
    }
}
