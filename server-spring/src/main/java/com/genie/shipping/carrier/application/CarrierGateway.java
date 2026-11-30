package com.genie.shipping.carrier.application;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;

public interface CarrierGateway {
    record Parcel(long orderId, long vendorId, String code, Integer shopId, Integer origin, int destination,
                  JsonNode address, int weight, int length, int width, int height, long cod, long checkoutFee,
                  List<Item> items) {}
    record Item(String name, int quantity) {}
    record Quote(String carrier, long fee, int estimatedDays, boolean isSelected) {}
    record Waybill(String carrier, String trackingCode, long fee) {}
    Quote quote(String carrier, Parcel parcel);
    Waybill create(String carrier, Parcel parcel);
}
