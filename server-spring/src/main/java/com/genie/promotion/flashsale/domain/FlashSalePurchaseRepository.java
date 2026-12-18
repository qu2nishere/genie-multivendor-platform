package com.genie.promotion.flashsale.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FlashSalePurchaseRepository extends JpaRepository<FlashSalePurchase, Long> {

    List<FlashSalePurchase> findByCheckoutSessionIdAndStatusOrderByIdAsc(Long sessionId, FlashSalePurchaseStatus status);

    List<FlashSalePurchase> findByCheckoutSessionIdOrderByIdAsc(Long sessionId);

    List<FlashSalePurchase> findByOrderIdOrderByIdAsc(Long orderId);
}
