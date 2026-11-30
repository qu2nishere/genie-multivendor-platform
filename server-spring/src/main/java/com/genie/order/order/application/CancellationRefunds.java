package com.genie.order.order.application;

public interface CancellationRefunds {
    void refund(long orderId, String reason);
}
