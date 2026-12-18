package com.genie.promotion.flashsale.domain;

import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FlashSaleCampaignRepository extends JpaRepository<FlashSaleCampaign, Long> {

    /** Chiến dịch toàn sàn ({@code vendor_id IS NULL}), mới nhất trước. */
    List<FlashSaleCampaign> findByVendorIdIsNullOrderByStartsAtDescIdDesc();

    List<FlashSaleCampaign> findByVendorIdIsNullAndStatusOrderByStartsAtAsc(FlashSaleStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM FlashSaleCampaign c WHERE c.id = :id")
    Optional<FlashSaleCampaign> lockById(@Param("id") Long id);

    /** Chiến dịch sàn chưa kết thúc có khung giờ GIAO với [startsAt, endsAt) — chặn chồng giờ (plan C6 D12). */
    @Query("""
            SELECT count(c) FROM FlashSaleCampaign c WHERE c.vendorId IS NULL AND c.status <> :ended
              AND c.startsAt < :endsAt AND c.endsAt > :startsAt AND (:excludeId IS NULL OR c.id <> :excludeId)""")
    long countOverlapping(@Param("startsAt") OffsetDateTime startsAt, @Param("endsAt") OffsetDateTime endsAt,
                          @Param("ended") FlashSaleStatus ended, @Param("excludeId") Long excludeId);

    /** Cron: chiến dịch tới giờ mở / đóng, bỏ qua dòng đang bị khóa (TS 10.3). */
    @Query(value = """
            SELECT * FROM flash_sale_campaigns WHERE status = :status AND
              ((:status = 'SCHEDULED' AND starts_at <= :now) OR (:status = 'ACTIVE'))
            ORDER BY id FOR UPDATE SKIP LOCKED""", nativeQuery = true)
    List<FlashSaleCampaign> lockDue(@Param("status") String status, @Param("now") OffsetDateTime now);

    List<FlashSaleCampaign> findByIdIn(Collection<Long> ids);
}
