package com.genie.order.cart.application;

import com.genie.auth.profile.application.AccountCounterContributor;
import java.util.Map;
import org.springframework.stereotype.Component;

/** {@code GET /me} → {@code counters.cart_items}: số dòng trong giỏ, cùng số với {@code GET /me/cart/count}. */
@Component
class CartCounter implements AccountCounterContributor {

    private final CartService cart;

    CartCounter(CartService cart) {
        this.cart = cart;
    }

    @Override
    public Map<String, Long> countersOf(long userId) {
        return Map.of("cart_items", cart.count(userId));
    }
}
