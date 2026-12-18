package com.genie.promotion.flashsale.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * FlashSalePurchase — suất Flash Sale đã giữ / đã mua của một người (ENTITY 4.10 mới — plan C6 D14, V30). UNIQUE một phần
 * {@code (flash_sale_item_id, user_id) WHERE status <> 'RELEASED'}: tối đa 1 suất / người / sản phẩm / chiến dịch.
 */
@Entity
@Table(name = "flash_sale_purchases")
@Getter @Setter @Builder @NoArgsConstructor(access = AccessLevel.PROTECTED) @AllArgsConstructor
public class FlashSalePurchase {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;                          // Khoá chính

    @Column(nullable = false)
    private Long campaignId;                  // FK → flash_sale_campaigns.id

    @Column(name = "flash_sale_item_id", nullable = false)
    private Long flashSaleItemId;             // FK → flash_sale_items.id — suất thuộc item nào

    @Column(nullable = false)
    private Long productVariantId;            // FK → product_variants.id

    @Column(nullable = false)
    private Long userId;                      // FK → users.id — người mua

    @Column(nullable = false)
    private Long checkoutSessionId;           // FK → checkout_sessions.id — phiên đặt hàng giữ suất

    @Column(nullable = false)
    private Long orderId;                     // FK → orders.id — đơn con chứa dòng giá Flash

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FlashSalePurchaseStatus status;   // RESERVED / SOLD / RELEASED

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private OffsetDateTime updatedAt;
}
