package com.genie.order.order.domain;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    /** {@code [orderId, Σ gross_amount, Σ commission_amount]} theo đơn — ký quỹ (UC-PAY-05; plan C3 D12). */
    @Query("SELECT i.orderId, SUM(i.grossAmount), SUM(i.commissionAmount) FROM OrderItem i "
            + "WHERE i.orderId IN :orderIds GROUP BY i.orderId")
    List<Object[]> sumGrossAndCommission(@Param("orderIds") Collection<Long> orderIds);
}
