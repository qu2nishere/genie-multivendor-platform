package com.genie.promotion.flashsale.application;

import com.genie.catalog.product.application.VariantFacade.VariantLine;
import com.genie.common.audit.AuditAction;
import com.genie.common.audit.AuditLogger;
import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.common.error.InvalidRequestException;
import com.genie.common.security.ClientInfo;
import com.genie.notification.inbox.application.NotificationCommand;
import com.genie.notification.inbox.application.NotificationFacade;
import com.genie.notification.inbox.application.NotificationKind;
import com.genie.promotion.flashsale.application.FlashSaleViews.AdminItem;
import com.genie.promotion.flashsale.application.FlashSaleViews.CampaignDetail;
import com.genie.promotion.flashsale.application.FlashSaleViews.CampaignRow;
import com.genie.promotion.flashsale.domain.FlashSaleCampaign;
import com.genie.promotion.flashsale.domain.FlashSaleCampaignRepository;
import com.genie.promotion.flashsale.domain.FlashSaleItem;
import com.genie.promotion.flashsale.domain.FlashSaleItemRepository;
import com.genie.promotion.flashsale.domain.FlashSaleItemStatus;
import com.genie.promotion.flashsale.domain.FlashSaleStatus;
import com.genie.promotion.voucher.application.VoucherReadModel;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Admin › Flash Sale — UC-PRO-05 (API 11.15; plan C6 D12): tạo chiến dịch sàn ({@code DRAFT}), duyệt / từ chối sản phẩm shop
 * đăng ký, lên lịch ({@code SCHEDULED} — cần ≥ 1 sản phẩm duyệt), kết thúc sớm. Khung giờ ≤ 24 giờ, bắt đầu sau hạn đăng
 * ký, không chồng giờ với chiến dịch sàn khác chưa kết thúc. Mỗi thao tác ghi nhật ký {@code FLASH_SALE_*}.
 */
@Service
public class FlashSaleAdminService {

    static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    static final Duration MAX_WINDOW = Duration.ofHours(24);

    private final FlashSaleCampaignRepository campaigns;
    private final FlashSaleItemRepository items;
    private final FlashSaleReadModel readModel;
    private final AuditLogger audit;
    private final NotificationFacade notifications;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public FlashSaleAdminService(FlashSaleCampaignRepository campaigns, FlashSaleItemRepository items,
                                 FlashSaleReadModel readModel, AuditLogger audit, NotificationFacade notifications,
                                 ApplicationEventPublisher events, Clock clock) {
        this.campaigns = campaigns;
        this.items = items;
        this.readModel = readModel;
        this.audit = audit;
        this.notifications = notifications;
        this.events = events;
        this.clock = clock;
    }

    /** Thân {@code POST /admin/flash-sales}. */
    public record CreateCommand(String name, OffsetDateTime startsAt, OffsetDateTime endsAt, Integer maxItemsPerShop,
                                LocalDate registrationDeadline) {
    }

    @Transactional(readOnly = true)
    public List<CampaignRow> list() {
        List<FlashSaleCampaign> list = campaigns.findByVendorIdIsNullOrderByStartsAtDescIdDesc();
        Map<Long, long[]> counts = readModel.itemCounts(list.stream().map(FlashSaleCampaign::getId).toList());
        return list.stream().map(c -> {
            long[] n = counts.getOrDefault(c.getId(), new long[3]);
            return new CampaignRow(c.getId(), c.getTitle(), vn(c.getStartsAt()), vn(c.getEndsAt()),
                    c.getRegistrationDeadline(), c.getMaxItemsPerShop(), c.getStatus().name(), n[0], n[1], n[2]);
        }).toList();
    }

    @Transactional(readOnly = true)
    public CampaignDetail get(long id) {
        return detail(find(id));
    }

    @Transactional
    public CampaignDetail create(long adminId, CreateCommand cmd, ClientInfo client) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        String name = cmd.name() == null ? "" : cmd.name().trim();
        if (name.length() < 3 || name.length() > 200) {
            throw InvalidRequestException.of("name", "LENGTH", cmd.name(), "Tên chiến dịch 3–200 ký tự.");
        }
        validateWindow(cmd, now);
        int maxItems = cmd.maxItemsPerShop() == null ? 20 : cmd.maxItemsPerShop();
        if (maxItems < 1 || maxItems > 100) {
            throw InvalidRequestException.of("max_items_per_shop", "OUT_OF_RANGE", maxItems,
                    "Số sản phẩm tối đa mỗi shop từ 1 đến 100.");
        }
        if (campaigns.countOverlapping(cmd.startsAt(), cmd.endsAt(), FlashSaleStatus.ENDED, null) > 0) {
            throw new BusinessException(ErrorCode.FLASH_SALE_OVERLAP);
        }
        FlashSaleCampaign c = campaigns.save(FlashSaleCampaign.builder().title(name).startsAt(cmd.startsAt())
                .endsAt(cmd.endsAt()).maxItemsPerShop(maxItems).registrationDeadline(cmd.registrationDeadline())
                .maxProducts(1000).status(FlashSaleStatus.DRAFT).build());
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("name", name);
        details.put("starts_at", cmd.startsAt().toString());
        details.put("ends_at", cmd.endsAt().toString());
        details.put("registration_deadline", cmd.registrationDeadline().toString());
        details.put("max_items_per_shop", maxItems);
        audit.record(AuditAction.FLASH_SALE_CREATED, adminId, String.valueOf(c.getId()), details, client, true);
        return detail(c);
    }

    /** {@code PATCH /admin/flash-sales/{id}/items/{itemId}} — chỉ khi chiến dịch {@code DRAFT}. */
    @Transactional
    public CampaignDetail reviewItem(long adminId, long id, long itemId, String status, String note, ClientInfo client) {
        FlashSaleCampaign c = campaigns.lockById(id).filter(x -> x.getVendorId() == null)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy chiến dịch Flash Sale."));
        requireStatus(c, FlashSaleStatus.DRAFT);
        FlashSaleItem item = items.findById(itemId).filter(i -> i.getCampaignId() == id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy sản phẩm đăng ký."));
        FlashSaleItemStatus to;
        try {
            to = FlashSaleItemStatus.valueOf(status == null ? "" : status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            to = null;
        }
        if (to == null || to == FlashSaleItemStatus.PENDING) {
            throw InvalidRequestException.of("status", "INVALID", status, "status ∈ APPROVED, REJECTED.");
        }
        String cleanNote = note == null || note.isBlank() ? null : note.trim();
        if (cleanNote != null && cleanNote.length() > 500) {
            throw InvalidRequestException.of("note", "TOO_LONG", null, "Ghi chú tối đa 500 ký tự.");
        }
        VariantLine v = item.getProductVariantId() == null ? null
                : readModel.variants(List.of(item.getProductVariantId())).get(item.getProductVariantId());
        if (to == FlashSaleItemStatus.APPROVED && (v == null || !FlashSaleItem.meetsDiscountRule(item.getFlashPrice(),
                BigDecimal.valueOf(v.unitPrice())))) {
            throw new BusinessException(ErrorCode.FLASH_SALE_PRICE_INVALID);
        }
        FlashSaleItemStatus from = item.getStatus();
        item.setStatus(to);
        item.setReviewNote(cleanNote);
        items.save(item);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("campaign_id", id);
        details.put("item_id", itemId);
        details.put("variant_id", item.getProductVariantId());
        details.put("from", from.name());
        details.put("to", to.name());
        details.put("note", cleanNote);
        audit.record(AuditAction.FLASH_SALE_ITEM_REVIEWED, adminId, String.valueOf(id), details, client, true);
        if (item.getVendorId() != null) {
            String product = v == null ? "Sản phẩm" : v.productName();
            notifications.send(NotificationCommand.of(item.getVendorId(), NotificationKind.FLASH_SALE_REMINDER,
                    to == FlashSaleItemStatus.APPROVED ? "Sản phẩm được duyệt vào Flash Sale"
                            : "Sản phẩm bị từ chối khỏi Flash Sale",
                    product + " — chiến dịch \"" + c.getTitle() + "\""
                            + (cleanNote == null ? "." : ". Ghi chú: " + cleanNote), null)
                    .withMetadata(Map.of("campaign_id", id, "item_id", itemId, "status", to.name())));
        }
        return detail(c);
    }

    @Transactional
    public CampaignDetail schedule(long adminId, long id, ClientInfo client) {
        FlashSaleCampaign c = lock(id);
        requireStatus(c, FlashSaleStatus.DRAFT);
        if (items.countByCampaignIdAndStatus(id, FlashSaleItemStatus.APPROVED) == 0) {
            throw new BusinessException(ErrorCode.FLASH_SALE_NO_APPROVED_ITEMS);
        }
        if (!c.getStartsAt().isAfter(OffsetDateTime.now(clock))) {
            throw InvalidRequestException.of("starts_at", "IN_PAST", null,
                    "Giờ bắt đầu đã qua — tạo chiến dịch mới với khung giờ khác.");
        }
        if (campaigns.countOverlapping(c.getStartsAt(), c.getEndsAt(), FlashSaleStatus.ENDED, c.getId()) > 0) {
            throw new BusinessException(ErrorCode.FLASH_SALE_OVERLAP);
        }
        c.schedule();
        campaigns.save(c);
        audit.record(AuditAction.FLASH_SALE_SCHEDULED, adminId, String.valueOf(id),
                Map.of("starts_at", c.getStartsAt().toString(), "ends_at", c.getEndsAt().toString()), client, true);
        events.publishEvent(new FlashSaleChangedEvent(id));
        return detail(c);
    }

    /** Kết thúc sớm (đang chạy) hoặc hủy lịch (đã lên lịch). */
    @Transactional
    public CampaignDetail end(long adminId, long id, ClientInfo client) {
        FlashSaleCampaign c = lock(id);
        if (c.getStatus() != FlashSaleStatus.ACTIVE && c.getStatus() != FlashSaleStatus.SCHEDULED) {
            throw state(c);
        }
        String from = c.getStatus().name();
        c.end();
        campaigns.save(c);
        audit.record(AuditAction.FLASH_SALE_ENDED, adminId, String.valueOf(id), Map.of("from", from, "reason", "ADMIN"),
                client, true);
        events.publishEvent(new FlashSaleChangedEvent(id));
        return detail(c);
    }

    // ===================== hỗ trợ =====================

    private void validateWindow(CreateCommand cmd, OffsetDateTime now) {
        if (cmd.startsAt() == null) {
            throw InvalidRequestException.of("starts_at", "REQUIRED", null, "Chọn giờ bắt đầu.");
        }
        if (cmd.endsAt() == null || !cmd.endsAt().isAfter(cmd.startsAt())) {
            throw InvalidRequestException.of("ends_at", "BEFORE_START", null, "Giờ kết thúc phải sau giờ bắt đầu.");
        }
        if (Duration.between(cmd.startsAt(), cmd.endsAt()).compareTo(MAX_WINDOW) > 0) {
            throw InvalidRequestException.of("ends_at", "TOO_LONG", null, "Một khung giờ Flash Sale tối đa 24 giờ.");
        }
        if (!cmd.startsAt().isAfter(now)) {
            throw InvalidRequestException.of("starts_at", "IN_PAST", null, "Giờ bắt đầu phải ở tương lai.");
        }
        LocalDate today = now.atZoneSameInstant(VN).toLocalDate();
        if (cmd.registrationDeadline() == null) {
            throw InvalidRequestException.of("registration_deadline", "REQUIRED", null, "Chọn hạn đăng ký.");
        }
        // Shop chỉ đăng ký được khi chiến dịch còn DRAFT — lên lịch là đóng đăng ký dù chưa hết hạn
        if (cmd.registrationDeadline().isBefore(today)
                || cmd.registrationDeadline().isAfter(cmd.startsAt().atZoneSameInstant(VN).toLocalDate())) {
            throw InvalidRequestException.of("registration_deadline", "OUT_OF_RANGE", cmd.registrationDeadline(),
                    "Hạn đăng ký từ hôm nay và không sau ngày bắt đầu.");
        }
    }

    private FlashSaleCampaign find(long id) {
        return campaigns.findById(id).filter(x -> x.getVendorId() == null)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy chiến dịch Flash Sale."));
    }

    private FlashSaleCampaign lock(long id) {
        return campaigns.lockById(id).filter(x -> x.getVendorId() == null)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy chiến dịch Flash Sale."));
    }

    private static void requireStatus(FlashSaleCampaign c, FlashSaleStatus expected) {
        if (c.getStatus() != expected) {
            throw state(c);
        }
    }

    static BusinessException state(FlashSaleCampaign c) {
        return new BusinessException(ErrorCode.FLASH_SALE_STATE, Map.of("status", c.getStatus().name()));
    }

    CampaignDetail detail(FlashSaleCampaign c) {
        List<FlashSaleItem> list = items.findByCampaignIdOrderByIdAsc(c.getId());
        Map<Long, VariantLine> vs = readModel.variantsOf(list);
        Map<Long, VoucherReadModel.ShopRef> shops = readModel.shopsOf(list.stream().map(FlashSaleItem::getVendorId).toList());
        List<AdminItem> rows = list.stream().map(i -> {
            VariantLine v = i.getProductVariantId() == null ? null : vs.get(i.getProductVariantId());
            VoucherReadModel.ShopRef s = i.getVendorId() == null ? null : shops.get(i.getVendorId());
            long ref = v == null ? 0 : v.unitPrice();
            return new AdminItem(i.getId(), i.getProductId(), i.getProductVariantId(), v == null ? null : v.productName(),
                    v == null ? null : v.variantName(), v == null ? null : v.imageUrl(), s == null ? null : s.id(),
                    s == null ? null : s.name(), ref, i.getFlashPrice().longValue(), i.getFlashStock(), i.getSoldCount(),
                    i.getReservedCount(), v == null ? 0 : v.available(), i.getStatus().name(),
                    v != null && FlashSaleItem.meetsDiscountRule(i.getFlashPrice(), BigDecimal.valueOf(ref)),
                    i.getReviewNote());
        }).toList();
        return new CampaignDetail(c.getId(), c.getTitle(), vn(c.getStartsAt()), vn(c.getEndsAt()),
                c.getRegistrationDeadline(), c.getMaxItemsPerShop(), c.getStatus().name(), rows);
    }

    static OffsetDateTime vn(OffsetDateTime t) {
        return t == null ? null : t.atZoneSameInstant(VN).toOffsetDateTime();
    }
}
