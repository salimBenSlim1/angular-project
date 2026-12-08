package com.blockstripe.commerce.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

@Entity
@Table(name = "orders")
public class OrderEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "order_number", nullable = false, unique = true, length = 40)
	private String orderNumber;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "customer_id", nullable = false)
	private CustomerEntity customer;

	@Column(nullable = false, length = 24)
	private String status;

	@Column(nullable = false, length = 3)
	private String currency;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal subtotal;

	@Column(name = "shipping_total", nullable = false, precision = 12, scale = 2)
	private BigDecimal shippingTotal;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal total;

	@Column(name = "shipping_address", nullable = false, columnDefinition = "text")
	private String shippingAddress;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@Column(name = "expires_at", nullable = false)
	private Instant expiresAt;

	@OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
	private List<OrderItemEntity> items = new ArrayList<>();

	@OneToOne(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
	private PaymentEntity payment;

	protected OrderEntity() {
	}

	public OrderEntity(
			String orderNumber,
			CustomerEntity customer,
			String shippingAddress,
			BigDecimal subtotal,
			BigDecimal shippingTotal,
			BigDecimal total) {
		this.orderNumber = orderNumber;
		this.customer = customer;
		this.shippingAddress = shippingAddress;
		this.subtotal = subtotal;
		this.shippingTotal = shippingTotal;
		this.total = total;
		this.status = "pending_payment";
		this.currency = "USD";
		this.expiresAt = Instant.now().plus(Duration.ofMinutes(35));
	}

	public void addItem(OrderItemEntity item) {
		items.add(item);
	}

	public void setPayment(PaymentEntity payment) {
		this.payment = payment;
	}

	public void markPaid() {
		this.status = "paid";
	}

	public void cancel() {
		this.status = "cancelled";
	}

	@PrePersist
	void onCreate() {
		Instant now = Instant.now();
		createdAt = now;
		updatedAt = now;
		if (expiresAt == null) {
			expiresAt = now.plus(Duration.ofMinutes(35));
		}
	}

	@PreUpdate
	void onUpdate() {
		updatedAt = Instant.now();
	}

	public String getOrderNumber() {
		return orderNumber;
	}

	public CustomerEntity getCustomer() {
		return customer;
	}

	public String getStatus() {
		return status;
	}

	public String getCurrency() {
		return currency;
	}

	public BigDecimal getSubtotal() {
		return subtotal;
	}

	public BigDecimal getShippingTotal() {
		return shippingTotal;
	}

	public BigDecimal getTotal() {
		return total;
	}

	public String getShippingAddress() {
		return shippingAddress;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getExpiresAt() {
		return expiresAt;
	}

	public List<OrderItemEntity> getItems() {
		return items;
	}

	public PaymentEntity getPayment() {
		return payment;
	}
}
