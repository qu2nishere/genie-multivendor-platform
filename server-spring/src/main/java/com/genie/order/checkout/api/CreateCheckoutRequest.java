package com.genie.order.checkout.api;

import com.genie.common.domain.PaymentMethod;
import com.genie.order.checkout.api.PreviewRequest.ShopCarrier;
import com.genie.order.checkout.application.CheckoutService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@code POST /me/checkout-sessions} (API_SPEC 6.10). {@code vouchers} như 6.8 — mã khách chọn không còn áp được lúc đặt
 * → {@code 422 GNE-VCH-4221} (plan C6 D11). Không gửi {@code vouchers} = không dùng mã (web luôn gửi bộ mã khách đang thấy).
 */
public record CreateCheckoutRequest(@NotEmpty List<@NotNull @Positive Long> cartItemIds, @NotNull @Positive Long addressId,
                                    @Valid PreviewRequest.Vouchers vouchers, Boolean useCoins,
                                    List<@Valid Note> notes, List<@Valid ShopCarrier> carriers,
                                    @NotNull PaymentMethod paymentMethod, @Size(max = 500) String returnUrl,
                                    @PositiveOrZero Long coinLimit) {

    public CreateCheckoutRequest(List<Long> cartItemIds, Long addressId, PreviewRequest.Vouchers vouchers,
                                 Boolean useCoins, List<Note> notes, PaymentMethod paymentMethod, String returnUrl) {
        this(cartItemIds, addressId, vouchers, useCoins, notes, null, paymentMethod, returnUrl, null);
    }

    public record Note(@NotNull Long shopId, @Size(max = CheckoutService.NOTE_MAX) String note) {
    }

    CheckoutService.PlaceCommand command() {
        Map<Long, String> byShop = new LinkedHashMap<>();
        if (notes != null) {
            notes.forEach(n -> byShop.put(n.shopId(), n.note()));
        }
        return new CheckoutService.PlaceCommand(cartItemIds, addressId,
                PreviewRequest.selection(vouchers, useCoins, coinLimit, false),
                byShop, PreviewRequest.carriersByShop(carriers), paymentMethod, returnUrl);
    }
}
