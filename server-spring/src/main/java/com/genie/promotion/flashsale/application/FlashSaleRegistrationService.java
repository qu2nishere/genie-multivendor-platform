package com.genie.promotion.flashsale.application;

import com.genie.catalog.product.application.VariantFacade.VariantLine;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import com.genie.promotion.flashsale.application.FlashSaleViews.EligibleProduct;
import com.genie.promotion.flashsale.application.FlashSaleViews.RegistrableCampaign;
import com.genie.promotion.flashsale.application.FlashSaleViews.SellerItem;
import com.genie.promotion.flashsale.domain.FlashSaleCampaign;
import com.genie.promotion.flashsale.domain.FlashSaleCampaignRepository;
import com.genie.promotion.flashsale.domain.FlashSaleItem;
import com.genie.promotion.flashsale.domain.FlashSaleItemRepository;
import com.genie.promotion.flashsale.domain.FlashSaleItemStatus;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seller › Khuyến mãi › Flash Sale — UC-PRO-05 b2 (API 10.7; plan C6 D13): shop đăng ký biến thể vào chiến dịch sàn đang
 * mở đăng ký. Luật: còn hạn đăng ký (hết ngày {@code registration_deadline} giờ VN), ≤ {@code max_items_per_shop}, giá Flash
 * ≤ 85% giá bán hiện tại (TLCN chưa có lịch sử giá 30 ngày), 1 ≤ suất ≤ tồn khả dụng. Đăng ký lại cùng biến thể = ghi đè và
 * chờ duyệt lại. Chiến dịch riêng của shop ngoài phạm vi TLCN (D21).
 */
@Service
public class FlashSaleRegistrationService {

    static final int ELIGIBLE_LIMIT = 200;

    private final FlashSaleCampaignRepository campaigns;
    private final FlashSaleItemRepository items;
    private final FlashSaleReadModel readModel;
    private final Clock clock;

    public FlashSaleRegistrationService(FlashSaleCampaignRepository campaigns, FlashSaleItemRepository items,
                                        FlashSaleReadModel readModel, Clock clock) {
        this.campaigns = campaigns;
        this.items = items;
        this.readModel = readModel;
        this.clock = clock;
    }

    /** Thân {@code POST /seller/flash-sales/{id}/items}: {@code variant_id} hoặc {@code product_id} (sản phẩm 1 biến thể). */
    public record RegisterCommand(Long productId, Long variantId, Long flashPrice, Integer flashStock) {
    }

    /** {@code GET /seller/flash-sales?registrable=true|false} — {@code false}: mọi chiến dịch sàn shop từng đăng ký / đang mở. */
    @Transactional(readOnly = true)
    public List<RegistrableCampaign> list(long vendorUserId, boolean registrableOnly) {
        LocalDate today = today();
        List<FlashSaleCampaign> list = campaigns.findByVendorIdIsNullOrderByStartsAtDescIdDesc();
        Map<Long, Long> mine = readModel.vendorItemCounts(vendorUserId, list.stream().map(FlashSaleCampaign::getId).toList());
        return list.stream()
                .filter(c -> registrableOnly ? c.isRegistrationOpen(today)
                        : c.isRegistrationOpen(today) || mine.getOrDefault(c.getId(), 0L) > 0)
                .map(c -> new RegistrableCampaign(c.getId(), c.getTitle(), FlashSaleAdminService.vn(c.getStartsAt()),
                        FlashSaleAdminService.vn(c.getEndsAt()), c.getRegistrationDeadline(), c.getMaxItemsPerShop(),
                        mine.getOrDefault(c.getId(), 0L), c.getStatus().name()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<EligibleProduct> eligibleProducts(long vendorUserId, long campaignId) {
        find(campaignId);
        List<Long> ids = readModel.sellableVariantIds(vendorUserId, ELIGIBLE_LIMIT);
        return readModel.variants(ids).values().stream().filter(VariantLine::purchasable)
                .filter(v -> v.vendorUserId() == vendorUserId)
                .map(v -> new EligibleProduct(v.productId(), v.variantId(), v.productName(), v.variantName(),
                        v.imageUrl(), v.unitPrice(),
                        FlashSaleItem.maxFlashPrice(BigDecimal.valueOf(v.unitPrice())).longValue(), v.available()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SellerItem> items(long vendorUserId, long campaignId) {
        find(campaignId);
        List<FlashSaleItem> list = items.findByCampaignIdAndVendorIdOrderByIdAsc(campaignId, vendorUserId);
        Map<Long, VariantLine> vs = readModel.variantsOf(list);
        return list.stream().map(i -> {
            VariantLine v = i.getProductVariantId() == null ? null : vs.get(i.getProductVariantId());
            return new SellerItem(i.getId(), i.getProductId(), i.getProductVariantId(), v == null ? null : v.productName(),
                    v == null ? null : v.variantName(), i.getFlashPrice().longValue(), i.getFlashStock(),
                    i.getSoldCount(), i.getStatus().name(), i.getReviewNote());
        }).toList();
    }

    /** Đăng ký / đăng ký lại (upsert) — trả item sau khi lưu. */
    @Transactional
    public SellerItem register(long vendorUserId, long campaignId, RegisterCommand cmd) {
        FlashSaleCampaign c = campaigns.lockById(campaignId).filter(x -> x.getVendorId() == null)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy chiến dịch Flash Sale."));
        if (!c.isRegistrationOpen(today())) {
            throw new BusinessException(ErrorCode.FLASH_SALE_REGISTRATION_CLOSED, "Chiến dịch đã hết hạn đăng ký.",
                    Map.of("reason", "DEADLINE_PASSED"));
        }
        Long variantId = cmd.variantId();
        if (variantId == null && cmd.productId() != null) {
            variantId = readModel.onlyVariantOf(vendorUserId, cmd.productId());
            if (variantId == null) {
                throw InvalidRequestException.of("variant_id", "REQUIRED", null,
                        "Sản phẩm có nhiều phân loại — chọn một phân loại.");
            }
        }
        if (variantId == null) {
            throw InvalidRequestException.of("variant_id", "REQUIRED", null, "Chọn sản phẩm và phân loại.");
        }
        VariantLine v = readModel.variants(List.of(variantId)).get(variantId);
        if (v == null || v.vendorUserId() != vendorUserId || !v.purchasable()) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy sản phẩm đang bán của shop.");
        }
        final long vid = variantId;
        Optional<FlashSaleItem> existing = items.findByCampaignIdAndProductVariantId(campaignId, vid);
        long others = items.findByCampaignIdAndVendorIdOrderByIdAsc(campaignId, vendorUserId).stream()
                .filter(i -> i.getProductVariantId() == null || i.getProductVariantId() != vid).count();
        if (existing.isEmpty() && others >= c.getMaxItemsPerShop()) {
            throw new BusinessException(ErrorCode.FLASH_SALE_REGISTRATION_CLOSED,
                    "Shop đã đăng ký đủ " + c.getMaxItemsPerShop() + " sản phẩm cho chiến dịch này.",
                    Map.of("reason", "MAX_ITEMS_REACHED", "max_items_per_shop", c.getMaxItemsPerShop()));
        }
        BigDecimal price = cmd.flashPrice() == null ? null : BigDecimal.valueOf(cmd.flashPrice());
        if (!FlashSaleItem.meetsDiscountRule(price, BigDecimal.valueOf(v.unitPrice()))) {
            throw new BusinessException(ErrorCode.FLASH_SALE_PRICE_INVALID,
                    Map.of("field", "flash_price", "max_flash_price",
                            FlashSaleItem.maxFlashPrice(BigDecimal.valueOf(v.unitPrice())).longValue()));
        }
        int stock = cmd.flashStock() == null ? 0 : cmd.flashStock();
        if (stock < 1 || stock > v.available()) {
            throw new BusinessException(ErrorCode.FLASH_SALE_PRICE_INVALID,
                    Map.of("field", "flash_stock", "stock", v.available()));
        }
        FlashSaleItem item = existing.orElseGet(() -> FlashSaleItem.builder().campaignId(campaignId)
                .productId(v.productId()).productVariantId(vid).vendorId(vendorUserId).build());
        if (item.getVendorId() != null && item.getVendorId() != vendorUserId) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy sản phẩm đang bán của shop.");
        }
        item.setFlashPrice(price);
        item.setFlashStock(stock);
        item.validateAgainst(v.available());
        item.setStatus(FlashSaleItemStatus.PENDING);
        item.setReviewNote(null);
        item = items.save(item);
        return new SellerItem(item.getId(), item.getProductId(), item.getProductVariantId(), v.productName(),
                v.variantName(), item.getFlashPrice().longValue(), item.getFlashStock(), item.getSoldCount(),
                item.getStatus().name(), null);
    }

    private FlashSaleCampaign find(long id) {
        return campaigns.findById(id).filter(x -> x.getVendorId() == null)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy chiến dịch Flash Sale."));
    }

    private LocalDate today() {
        return clock.instant().atZone(FlashSaleAdminService.VN).toLocalDate();
    }
}
