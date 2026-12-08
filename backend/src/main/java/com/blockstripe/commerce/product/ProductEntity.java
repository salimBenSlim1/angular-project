package com.blockstripe.commerce.product;

import java.math.BigDecimal;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "products")
public class ProductEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, unique = true, length = 140)
	private String slug;

	@Column(nullable = false, length = 160)
	private String name;

	@Column(nullable = false, length = 80)
	private String category;

	@Column(nullable = false, columnDefinition = "text")
	private String description;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal price;

	@Column(name = "compare_at_price", precision = 12, scale = 2)
	private BigDecimal compareAtPrice;

	@Column(name = "image_url", nullable = false, columnDefinition = "text")
	private String imageUrl;

	@Column(nullable = false, precision = 2, scale = 1)
	private BigDecimal rating;

	@Column(name = "review_count", nullable = false)
	private int reviewCount;

	@Column(length = 40)
	private String badge;

	@Column(name = "stock_quantity", nullable = false)
	private int stockQuantity;

	@Column(name = "is_active", nullable = false)
	private boolean active;

	@Version
	@Column(nullable = false)
	private long version;

	protected ProductEntity() {
	}

	public Long getId() {
		return id;
	}

	public String getSlug() {
		return slug;
	}

	public String getName() {
		return name;
	}

	public String getCategory() {
		return category;
	}

	public String getDescription() {
		return description;
	}

	public BigDecimal getPrice() {
		return price;
	}

	public BigDecimal getCompareAtPrice() {
		return compareAtPrice;
	}

	public String getImageUrl() {
		return imageUrl;
	}

	public BigDecimal getRating() {
		return rating;
	}

	public int getReviewCount() {
		return reviewCount;
	}

	public String getBadge() {
		return badge;
	}

	public int getStockQuantity() {
		return stockQuantity;
	}

	public void reduceStock(int quantity) {
		if (quantity < 1 || stockQuantity < quantity) {
			throw new IllegalStateException("Insufficient product stock");
		}
		stockQuantity -= quantity;
	}

	public void restoreStock(int quantity) {
		if (quantity < 1) {
			throw new IllegalArgumentException("Restock quantity must be positive");
		}
		stockQuantity += quantity;
	}
}
