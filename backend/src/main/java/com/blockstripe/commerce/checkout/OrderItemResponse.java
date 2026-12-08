package com.blockstripe.commerce.checkout;

import java.math.BigDecimal;

public record OrderItemResponse(
		String name,
		String imageUrl,
		BigDecimal unitPrice,
		int quantity,
		BigDecimal lineTotal) {
}
