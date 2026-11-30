package com.genie.order.order.application;

import com.genie.common.security.ClientInfo;
import com.genie.order.order.domain.OrderRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class AutoConfirmOrdersJob {
    private final OrderRepository orders;
    private final OrderLifecycleService lifecycle;
    private final Clock clock;

    @Scheduled(fixedDelayString = "PT15M")
    @Transactional
    public void run() {
        orders.lockAwaitingConfirmation(OffsetDateTime.now(clock).minusHours(24))
                .forEach(order -> lifecycle.confirm(order, true, ClientInfo.system()));
    }
}
