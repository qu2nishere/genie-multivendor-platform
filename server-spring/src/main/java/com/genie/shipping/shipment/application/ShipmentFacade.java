package com.genie.shipping.shipment.application;

import com.genie.shipping.carrier.application.CarrierGateway.*;
import com.genie.shipping.carrier.application.CarrierRouter;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ShipmentFacade {
    private final CarrierRouter router;
    private final JdbcTemplate jdbc;

    public List<Quote> quotes(Parcel parcel) { return router.quotes(parcel); }

}
