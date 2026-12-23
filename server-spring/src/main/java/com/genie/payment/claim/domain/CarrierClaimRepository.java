package com.genie.payment.claim.domain;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CarrierClaimRepository extends JpaRepository<CarrierClaim, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CarrierClaim c WHERE c.id = :id")
    Optional<CarrierClaim> lockById(@Param("id") long id);

    Optional<CarrierClaim> findByShipmentIdAndKindIn(Long shipmentId, Collection<CarrierClaimKind> kinds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT c FROM CarrierClaim c WHERE c.orderId = :orderId AND c.status = :status
            ORDER BY c.id""")
    List<CarrierClaim> lockByOrderAndStatus(@Param("orderId") long orderId, @Param("status") CarrierClaimStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CarrierClaim c WHERE c.refundRequestId = :rr AND c.kind = :kind")
    Optional<CarrierClaim> lockByRefundRequest(@Param("rr") long refundRequestId, @Param("kind") CarrierClaimKind kind);

    boolean existsByOrderIdAndKindAndStatus(Long orderId, CarrierClaimKind kind, CarrierClaimStatus status);

    @Query("""
            SELECT c FROM CarrierClaim c
            WHERE (:status IS NULL OR c.status = :status) AND (:kind IS NULL OR c.kind = :kind)
              AND (:carrier IS NULL OR c.carrierType = :carrier)
            ORDER BY CASE WHEN c.status = com.genie.payment.claim.domain.CarrierClaimStatus.PENDING_REVIEW THEN 0 ELSE 1 END,
                     c.id DESC""")
    Page<CarrierClaim> search(@Param("status") CarrierClaimStatus status, @Param("kind") CarrierClaimKind kind,
                              @Param("carrier") String carrier, Pageable page);

    long countByStatus(CarrierClaimStatus status);
}
