// Cài cổng ký quỹ của order bằng EscrowFacade (UC-ORD-10, 11, 12; plan 2026-11-30 C5 Q11) — cạnh payment → order đã có (C3)
package com.genie.payment.escrow.application;

import com.genie.order.order.application.OrderEscrowGateway;
import com.genie.payment.escrow.domain.EscrowLedgerRepository;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OrderEscrowGatewayImpl implements OrderEscrowGateway {

    private final EscrowFacade facade;
    private final EscrowLedgerRepository escrows;

    public OrderEscrowGatewayImpl(EscrowFacade facade, EscrowLedgerRepository escrows) {
        this.facade = facade;
        this.escrows = escrows;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<EscrowView> of(long orderId) {
        return escrows.findByOrderId(orderId).map(e -> new EscrowView(e.getStatus().name(), e.getReleaseEligibleAt()));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean releaseNow(long orderId, OffsetDateTime now) {
        return facade.releaseNow(orderId, now);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void closeUnfunded(long orderId) {
        facade.closeUnfunded(orderId);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void closeReturned(long orderId) {
        facade.closeUncollected(orderId);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void chargeShopShipping(long orderId, long fee) {
        facade.chargeShopShipping(orderId, fee);
    }
}
