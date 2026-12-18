package com.genie.order.order.application;

import com.genie.vendor.settings.application.VacationOrderGuard;
import java.util.List;
import org.springframework.stereotype.Component;

/** Module order cài cổng {@link VacationOrderGuard} (UC-VND-19; plan C10 D2): đơn chưa bàn giao chặn bật chế độ nghỉ. */
@Component
public class VacationOrderGuardImpl implements VacationOrderGuard {

    private final OpenOrders open;

    public VacationOrderGuardImpl(OpenOrders open) {
        this.open = open;
    }

    @Override
    public List<String> pendingOrderCodes(long vendorUserId) {
        return open.awaitingHandoverOf(vendorUserId);
    }
}
