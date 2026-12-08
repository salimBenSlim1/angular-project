package com.blockstripe.commerce.order;

import java.math.BigDecimal;
import com.blockstripe.commerce.product.ProductEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "order_items")
public class OrderItemEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "order_id", nullable = false)
	private OrderEntity order;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "product_id")
	private ProductEntity product;

	@Column(name = "product_slug", nullable = false, length = 140)
	private String productSlug;

	@Column(name = "product_name", nullable = false, length = 160)
	private String productName;

	@Column(name = "image_url", nullable = false, columnDefinition = "text")
	private String imageUrl;

	@Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
	private BigDecimal unitPrice;

	@Column(nullable = false)
	private int quantity;

	@Column(name = "line_total", nullable = false, precision = 12, scale = 2)
	private BigDecimal lineTotal;

	protected OrderItemEntity() {
	}

	public OrderItemEntity(OrderEntity order, ProductEntity product, int quantity) {
		this.order = order;
		this.product = product;
		this.productSlug = product.getSlug();
		this.productName = product.getName();
		this.imageUrl = product.getImageUrl();
		this.unitPrice = product.getPrice();
		this.quantity = quantity;
		this.lineTotal = product.getPrice().multiply(BigDecimal.valueOf(quantity));
	}

	public String getProductName() {
		return productName;
	}

	public String getImageUrl() {
		return imageUrl;
	}

	public BigDecimal getUnitPrice() {
		return unitPrice;
	}

	public int getQuantity() {
		return quantity;
	}

	public BigDecimal getLineTotal() {
		return lineTotal;
	}

	public ProductEntity getProduct() {
		return product;
	}
}
