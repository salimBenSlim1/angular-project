package com.blockstripe.commerce.product;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/products")
public class ProductController {
	private final ProductRepository products;

	public ProductController(ProductRepository products) {
		this.products = products;
	}

	@GetMapping
	@Transactional(readOnly = true)
	public List<Product> getProducts(
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String q) {
		String query = q == null ? "" : q.trim().toLowerCase();
		return products.findAllByActiveTrueOrderByIdAsc().stream()
				.filter(product -> category == null || category.isBlank()
						|| product.getCategory().equalsIgnoreCase(category.trim()))
				.filter(product -> query.isBlank()
						|| (product.getName() + " " + product.getDescription() + " " + product.getCategory())
								.toLowerCase().contains(query))
				.map(this::toProduct)
				.toList();
	}

	@GetMapping("/{slug}")
	@Transactional(readOnly = true)
	public Product getProduct(@PathVariable String slug) {
		return products.findBySlugAndActiveTrue(slug)
				.map(this::toProduct)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
	}

	private Product toProduct(ProductEntity entity) {
		return new Product(
				entity.getId().toString(),
				entity.getSlug(),
				entity.getName(),
				entity.getCategory(),
				entity.getDescription(),
				entity.getPrice(),
				entity.getCompareAtPrice(),
				entity.getRating().doubleValue(),
				entity.getReviewCount(),
				entity.getBadge(),
				entity.getImageUrl());
	}
}
