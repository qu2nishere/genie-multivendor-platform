package com.genie.promotion.flashsale.application;

import com.genie.catalog.product.application.VariantFacade.VariantLine;
import com.genie.common.audit.AuditAction;
import com.genie.common.audit.AuditActor;
import com.genie.common.audit.AuditLogger;
import com.genie.common.security.ClientInfo;
import com.genie.notification.inbox.application.NotificationCommand;
import com.genie.notification.inbox.application.NotificationFacade;
import com.genie.notification.inbox.application.NotificationKind;
import com.genie.notification.inbox.application.NotificationLink;
import com.genie.promotion.flashsale.domain.FlashSaleCampaign;
import com.genie.promotion.flashsale.domain.FlashSaleCampaignRepository;
import com.genie.promotion.flashsale.domain.FlashSaleItem;
import com.genie.promotion.flashsale.domain.FlashSaleItemRepository;
import com.genie.promotion.flashsale.domain.FlashSaleItemStatus;
import com.genie.promotion.flashsale.domain.FlashSaleStatus;
import com.genie.social.follow.application.ShopFollowFacade;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Mở / đóng Flash Sale đúng giờ — UC-PRO-05 b4–5 (API 12.2 mỗi phút; plan C6 D15, D19, N7). Mỗi lượt hai transaction,
 * khóa chiến dịch {@code FOR UPDATE SKIP LOCKED}:
 * <ul>
 *   <li>{@code SCHEDULED} tới giờ → kiểm lại tồn từng sản phẩm đã duyệt (tồn giảm → hạ số suất + báo shop) → {@code ACTIVE}
 *       → nhắc người theo dõi các shop có sản phẩm ({@code FLASH_SALE_REMINDER}, 1 / người / chiến dịch).</li>
 *   <li>{@code ACTIVE} hết giờ hoặc mọi sản phẩm đã bán hết suất → {@code ENDED}.</li>
 * </ul>
 */
@Component
public class FlashSaleClockJob {

    private static final Logger log = LoggerFactory.getLogger(FlashSaleClockJob.class);

    private final FlashSaleCampaignRepository campaigns;
    private final FlashSaleItemRepository items;
    private final FlashSaleReadModel readModel;
    private final ShopFollowFacade follows;
    private final NotificationFacade notifications;
    private final AuditLogger audit;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate tx;
    private final Clock clock;

    public FlashSaleClockJob(FlashSaleCampaignRepository campaigns, FlashSaleItemRepository items,
                             FlashSaleReadModel readModel, ShopFollowFacade follows, NotificationFacade notifications,
                             AuditLogger audit, ApplicationEventPublisher events, PlatformTransactionManager txManager,
                             Clock clock) {
        this.campaigns = campaigns;
        this.items = items;
        this.readModel = readModel;
        this.follows = follows;
        this.notifications = notifications;
        this.audit = audit;
        this.events = events;
        this.tx = new TransactionTemplate(txManager);
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "PT60S", initialDelayString = "PT20S")
    public void scheduled() {
        try {
            tick();
        } catch (RuntimeException e) {
            log.error("Cron Flash Sale lỗi: {}", e.getMessage(), e);
        }
    }

    /** Một lượt mở + đóng; trả {@code {số chiến dịch mở, số chiến dịch đóng}} (test gọi thẳng). */
    public int[] tick() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        Integer opened = tx.execute(s -> open(now));
        Integer closed = tx.execute(s -> close(now));
        return new int[] {opened == null ? 0 : opened, closed == null ? 0 : closed};
    }

    private int open(OffsetDateTime now) {
        int n = 0;
        for (FlashSaleCampaign c : campaigns.lockDue(FlashSaleStatus.SCHEDULED.name(), now)) {
            List<FlashSaleItem> approved = items.findByCampaignIdAndStatusOrderByIdAsc(c.getId(), FlashSaleItemStatus.APPROVED);
            Map<Long, VariantLine> vs = readModel.variantsOf(approved);
            List<NotificationCommand> shopNotes = new ArrayList<>();
            Set<Long> vendors = new LinkedHashSet<>();
            for (FlashSaleItem i : approved) {
                VariantLine v = i.getProductVariantId() == null ? null : vs.get(i.getProductVariantId());
                int available = v == null || !v.purchasable() ? 0 : v.available();
                int before = i.getFlashStock();
                if (i.capStockTo(available)) {
                    items.save(i);
                    if (i.getVendorId() != null) {
                        shopNotes.add(NotificationCommand.of(i.getVendorId(), NotificationKind.FLASH_SALE_REMINDER,
                                "Suất Flash Sale đã được điều chỉnh",
                                (v == null ? "Sản phẩm" : v.productName()) + ": còn " + i.getFlashStock() + " / " + before
                                        + " suất do tồn kho giảm trước giờ mở bán \"" + c.getTitle() + "\".", null));
                    }
                }
                if (i.getVendorId() != null && i.getFlashStock() > 0) {
                    vendors.add(i.getVendorId());
                }
            }
            c.activate(now);
            campaigns.save(c);
            audit.record(AuditAction.FLASH_SALE_SCHEDULED, AuditActor.SYSTEM, String.valueOf(c.getId()),
                    Map.of("to", "ACTIVE", "reason", "CLOCK"), ClientInfo.system(), true);
            notifications.sendMany(shopNotes);
            notifications.sendMany(reminders(c, vendors));
            events.publishEvent(new FlashSaleChangedEvent(c.getId()));
            n++;
        }
        return n;
    }

    private int close(OffsetDateTime now) {
        int n = 0;
        for (FlashSaleCampaign c : campaigns.lockDue(FlashSaleStatus.ACTIVE.name(), now)) {
            List<FlashSaleItem> approved = items.findByCampaignIdAndStatusOrderByIdAsc(c.getId(), FlashSaleItemStatus.APPROVED);
            boolean timeUp = !now.isBefore(c.getEndsAt());
            boolean soldOut = !approved.isEmpty() && approved.stream().allMatch(i -> i.getSoldCount() >= i.getFlashStock());
            if (!timeUp && !soldOut) {
                continue;
            }
            c.end();
            campaigns.save(c);
            audit.record(AuditAction.FLASH_SALE_ENDED, AuditActor.SYSTEM, String.valueOf(c.getId()),
                    Map.of("from", "ACTIVE", "reason", timeUp ? "TIME_UP" : "SOLD_OUT"), ClientInfo.system(), true);
            events.publishEvent(new FlashSaleChangedEvent(c.getId()));
            n++;
        }
        return n;
    }

    /** Nhắc người theo dõi các shop có sản phẩm — mỗi người một thông báo cho chiến dịch. */
    private List<NotificationCommand> reminders(FlashSaleCampaign c, Set<Long> vendors) {
        Set<Long> users = new LinkedHashSet<>();
        for (Long vendor : vendors) {
            users.addAll(follows.followerIdsOf(vendor));
        }
        users.removeAll(vendors);
        List<NotificationCommand> out = new ArrayList<>();
        for (Long u : users) {
            out.add(NotificationCommand.of(u, NotificationKind.FLASH_SALE_REMINDER, "Flash Sale đang diễn ra!",
                    "\"" + c.getTitle() + "\" đã mở bán — shop bạn theo dõi có sản phẩm giá sốc, số suất có hạn.",
                    NotificationLink.of(NotificationLink.HOME)).withMetadata(Map.of("campaign_id", c.getId())));
        }
        return out;
    }
}
