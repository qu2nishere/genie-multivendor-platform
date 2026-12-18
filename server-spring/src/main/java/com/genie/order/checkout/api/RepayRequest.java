package com.genie.order.checkout.api;

import com.genie.common.domain.PaymentMethod;
import jakarta.validation.constraints.Size;

/** Body 6.12 {@code { "payment_method": "VIETQR", "return_url": "https://genie.vn/checkout/result" }} — plan C3 E05.05. */
public record RepayRequest(PaymentMethod paymentMethod, @Size(max = 500) String returnUrl) {
}
