package com.genie.support.refund.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefundRequestItemRepository extends JpaRepository<RefundRequestItem, Long> {

    List<RefundRequestItem> findByRefundRequestIdOrderByIdAsc(Long refundRequestId);

    /**
     * Số lượng đã hoàn / đang chờ hoàn của từng dòng đơn ({@code APPROVED}, {@code REFUNDED}) — trừ ra khi tính phần còn trả
     * được (plan C8 D3; TS 14 hoàn nhiều lần). Trả {@code [order_item_id, tổng quantity]}.
     */
    @Query(value = """
            SELECT i.order_item_id, SUM(i.quantity) FROM refund_request_items i
            JOIN refund_requests r ON r.id = i.refund_request_id
            WHERE r.order_id = :orderId AND r.status IN ('APPROVED', 'REFUNDED') AND r.id <> :exceptId
            GROUP BY i.order_item_id""", nativeQuery = true)
    List<Object[]> claimedQuantities(@Param("orderId") long orderId, @Param("exceptId") long exceptId);
}
