package com.genie.promotion.flashsale.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FlashSaleItemRepository extends JpaRepository<FlashSaleItem, Long> {

    List<FlashSaleItem> findByCampaignIdOrderByIdAsc(Long campaignId);

    List<FlashSaleItem> findByCampaignIdAndVendorIdOrderByIdAsc(Long campaignId, Long vendorId);

    List<FlashSaleItem> findByCampaignIdAndStatusOrderByIdAsc(Long campaignId, FlashSaleItemStatus status);

    List<FlashSaleItem> findByCampaignIdIn(Collection<Long> campaignIds);

    Optional<FlashSaleItem> findByCampaignIdAndProductVariantId(Long campaignId, Long productVariantId);

    long countByCampaignIdAndStatus(Long campaignId, FlashSaleItemStatus status);
}
