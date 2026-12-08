package com.blockstripe.commerce.checkout;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
		String orderNumber,
		String status,
		String paymentStatus,
		String paymentMethod,
		String customerName,
		String customerEmail,
		String shippingAddress,
		String currency,
		BigDecimal subtotal,
		BigDecimal shippingTotal,
		BigDecimal total,
		Instant createdAt,
		List<OrderItemResponse> items,
		String paymentReference,
		BigDecimal cryptoAmount,
		String cryptoCurrency) {
}
