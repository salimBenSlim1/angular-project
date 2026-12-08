package com.blockstripe.commerce.product;

import java.math.BigDecimal;

public record Product(
		String id,
		String slug,
		String name,
		String category,
		String description,
		BigDecimal price,
		BigDecimal compareAtPrice,
		double rating,
		int reviewCount,
		String badge,
		String imageUrl) {
}
