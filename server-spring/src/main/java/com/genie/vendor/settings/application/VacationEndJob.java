// Kết thúc chế độ nghỉ khi tới ngày mở lại — UC-VND-19 b4 (API_SPEC 12.2; plan C10 D4)
package com.genie.vendor.settings.application;

import com.genie.vendor.shop.domain.VendorProfile;
import com.genie.vendor.shop.domain.VendorProfileRepository;
import com.genie.vendor.shop.event.ShopVacationChangedEvent;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Phút 0 mỗi giờ (giờ Việt Nam): shop có {@code vacation_ends_at <= now} → {@code endVacation()}. Khóa {@code FOR UPDATE SKIP
 * LOCKED} theo lô {@value #BATCH} — hai phiên bản backend chạy cùng lúc không xử lý trùng. Cache xóa sau commit (sự kiện).
 * Trong lúc chờ job, các màn đọc đã coi shop hết nghỉ vì {@code isOnVacation} so với {@code now}.
 */
@Slf4j
@Component
public class VacationEndJob {

    static final int BATCH = 200;

    private final VendorProfileRepository profiles;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public VacationEndJob(VendorProfileRepository profiles, ApplicationEventPublisher events, Clock clock) {
        this.profiles = profiles;
        this.events = events;
        this.clock = clock;
    }

    @Scheduled(cron = "${genie.vendor.vacation-end-cron:0 0 * * * *}", zone = "Asia/Ho_Chi_Minh")
    @Transactional
    public void run() {
        List<VendorProfile> due = profiles.lockVacationsEndedBefore(OffsetDateTime.now(clock), BATCH);
        for (VendorProfile p : due) {
            p.endVacation();
            events.publishEvent(new ShopVacationChangedEvent(p.getId(), p.getUserId(), false));
        }
        if (!due.isEmpty()) {
            log.info("Đã mở bán lại {} shop hết thời gian tạm nghỉ", due.size());
        }
    }
}
