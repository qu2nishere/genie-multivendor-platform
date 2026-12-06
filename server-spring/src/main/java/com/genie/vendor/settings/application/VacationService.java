package com.genie.vendor.settings.application;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;
import com.genie.vendor.shop.application.SellerContext;
import com.genie.vendor.shop.domain.VendorProfile;
import com.genie.vendor.shop.domain.VendorProfileRepository;
import com.genie.vendor.shop.event.ShopVacationChangedEvent;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Chế độ tạm nghỉ — UC-VND-19 (API_SPEC 10.11; plan C10 D1–D4, N6). Khóa hồ sơ shop, kiểm đơn chưa bàn giao qua
 * {@link VacationOrderGuard} và ghi trong <b>một</b> transaction; cache trang shop / sản phẩm / voucher xóa sau commit qua
 * {@link ShopVacationChangedEvent}.
 */
@Service
public class VacationService {

    /** Tối đa 30 ngày mỗi lần (UC-VND-19 b1). */
    static final Duration MAX_LENGTH = Duration.ofDays(30);
    static final int MESSAGE_MAX = 300;

    private final VendorProfileRepository profiles;
    private final SellerContext sellers;
    private final List<VacationOrderGuard> guards;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public VacationService(VendorProfileRepository profiles, SellerContext sellers, List<VacationOrderGuard> guards,
                           ApplicationEventPublisher events, Clock clock) {
        this.profiles = profiles;
        this.sellers = sellers;
        this.guards = guards;
        this.events = events;
        this.clock = clock;
    }

    /** Khối {@code vacation} của API 10.11. */
    public record Vacation(OffsetDateTime endsAt, String message) {
    }

    /**
     * Bật (hoặc đang nghỉ thì đổi ngày mở lại / lời nhắn). {@code ends_at} ∉ (now, now + 30 ngày] → {@code 422 GNE-VND-4224};
     * còn đơn chưa bàn giao → {@code 409 GNE-VND-4092 {pending_order_codes}}.
     */
    @Transactional
    public Vacation start(long userId, OffsetDateTime endsAt, String message) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (endsAt == null || !endsAt.isAfter(now) || endsAt.isAfter(now.plus(MAX_LENGTH))) {
            throw new BusinessException(ErrorCode.VACATION_RANGE_INVALID, Map.of("field", "ends_at"));
        }
        String text = message == null || message.isBlank() ? null : message.trim();
        if (text != null && text.length() > MESSAGE_MAX) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "Lời nhắn tối đa 300 ký tự.", Map.of("field", "message"));
        }
        VendorProfile p = profiles.findByIdForUpdate(sellers.current(userId).vendorProfileId()).orElseThrow();
        if (!p.isOnVacation(now)) {
            List<String> pending = new ArrayList<>();
            for (VacationOrderGuard g : guards) {
                pending.addAll(g.pendingOrderCodes(p.getUserId()));
            }
            if (!pending.isEmpty()) {
                throw new BusinessException(ErrorCode.VACATION_ORDERS_PENDING,
                        Map.of("pending_order_codes", pending.stream().distinct().limit(20).toList()));
            }
        }
        p.startVacation(now, endsAt, text, now);
        events.publishEvent(new ShopVacationChangedEvent(p.getId(), p.getUserId(), true));
        return new Vacation(p.getVacationEndsAt(), p.getVacationMessage());
    }

    /** Mở bán lại ngay — gọi lại khi không nghỉ vẫn thành công (idempotent). */
    @Transactional
    public void end(long userId) {
        VendorProfile p = profiles.findByIdForUpdate(sellers.current(userId).vendorProfileId()).orElseThrow();
        if (p.getVacationStartsAt() == null && p.getVacationEndsAt() == null) {
            return;
        }
        p.endVacation();
        events.publishEvent(new ShopVacationChangedEvent(p.getId(), p.getUserId(), false));
    }
}
