package com.genie.order.order.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Long> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select o from Order o where o.id = :id and o.vendorId = :vendorId")
    java.util.Optional<Order> lockForVendor(long id, long vendorId);

    @org.springframework.data.jpa.repository.Query(value = """
            select * from orders where
            (payment_method = 'COD' and status = 'PENDING_PAYMENT' and created_at <= :cutoff)
            or (payment_method <> 'COD' and status = 'PAID' and payment_confirmed_at <= :cutoff)
            order by id limit 100 for update skip locked
            """, nativeQuery = true)
    List<Order> lockAwaitingConfirmation(java.time.OffsetDateTime cutoff);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select o from Order o where o.id = :id")
    java.util.Optional<Order> lockById(long id);

    List<Order> findByCheckoutSessionIdOrderByIdAsc(Long checkoutSessionId);
}
