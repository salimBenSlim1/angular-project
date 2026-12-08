package com.blockstripe.commerce.checkout;

public record CheckoutResponse(OrderResponse order, String checkoutUrl) {
}
