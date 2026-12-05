package com.genie.support.refund.domain;

import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefundRequestRepository extends JpaRepository<RefundRequest, Long> {

    /** Khóa yêu cầu trước mọi thao tác (thao tác tay và cron không chồng nhau — plan C8 N5). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RefundRequest r WHERE r.id = :id")
    Optional<RefundRequest> lockById(@Param("id") long id);

    /** Cron: khóa nếu còn ở trạng thái mong đợi, luồng khác đang giữ → rỗng (để lượt sau). */
    @Query(value = "SELECT * FROM refund_requests WHERE id = :id AND status = :status FOR UPDATE SKIP LOCKED",
            nativeQuery = true)
    Optional<RefundRequest> lockIfFree(@Param("id") long id, @Param("status") String status);

    boolean existsByOrderIdAndStatusIn(Long orderId, Collection<RefundStatus> statuses);

    List<RefundRequest> findByOrderIdOrderByIdDesc(Long orderId);

    /** Yêu cầu đang chờ một tác vụ sau khi đối soát COD (D11) — {@code APPROVED} của đơn. */
    Optional<RefundRequest> findFirstByOrderIdAndStatusOrderByIdDesc(Long orderId, RefundStatus status);

    /** Hạn chót (D8): {@code REQUESTED} quá {@code shop_response_due_at}. */
    @Query(value = """
            SELECT id FROM refund_requests WHERE status = 'REQUESTED' AND shop_response_due_at <= :now
            ORDER BY shop_response_due_at, id LIMIT :limit""", nativeQuery = true)
    List<Long> dueShopSilent(@Param("now") OffsetDateTime now, @Param("limit") int limit);

    /** {@code AWAITING_EVIDENCE} quá 48 giờ. */
    @Query(value = """
            SELECT id FROM refund_requests WHERE status = 'AWAITING_EVIDENCE' AND evidence_requested_at <= :cutoff
            ORDER BY evidence_requested_at, id LIMIT :limit""", nativeQuery = true)
    List<Long> dueEvidence(@Param("cutoff") OffsetDateTime cutoff, @Param("limit") int limit);

    /** {@code SHOP_REJECTED} quá 48 giờ khách không khiếu nại. */
    @Query(value = """
            SELECT id FROM refund_requests WHERE status = 'SHOP_REJECTED' AND shop_rejected_at <= :cutoff
            ORDER BY shop_rejected_at, id LIMIT :limit""", nativeQuery = true)
    List<Long> dueCustomerSilent(@Param("cutoff") OffsetDateTime cutoff, @Param("limit") int limit);

    /** {@code AWAITING_RETURN_SHIPMENT} quá {@code return_due_at} mà hãng chưa lấy hàng. */
    @Query(value = """
            SELECT id FROM refund_requests WHERE status = 'AWAITING_RETURN_SHIPMENT' AND return_shipped_at IS NULL
              AND return_due_at <= :now
            ORDER BY return_due_at, id LIMIT :limit""", nativeQuery = true)
    List<Long> dueReturnShipment(@Param("now") OffsetDateTime now, @Param("limit") int limit);
}
