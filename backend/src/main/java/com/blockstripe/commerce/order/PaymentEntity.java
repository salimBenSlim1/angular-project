package com.blockstripe.commerce.order;

import java.math.BigDecimal;
import java.time.Instant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

@Entity
@Table(name = "payments")
public class PaymentEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "order_id", nullable = false, unique = true)
	private OrderEntity order;

	@Column(nullable = false, length = 16)
	private String method;

	@Column(nullable = false, length = 16)
	private String status;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal amount;

	@Column(name = "stripe_session_id", unique = true)
	private String stripeSessionId;

	@Column(name = "wallet_transaction_hash", length = 66, unique = true)
	private String walletTransactionHash;

	@Column(name = "crypto_amount", precision = 36, scale = 18)
	private BigDecimal cryptoAmount;

	@Column(name = "crypto_currency", length = 8)
	private String cryptoCurrency;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected PaymentEntity() {
	}

	public PaymentEntity(OrderEntity order, String method, BigDecimal amount) {
		this.order = order;
		this.method = method;
		this.amount = amount;
		this.status = "pending";
	}

	public void setStripeSessionId(String stripeSessionId) {
		this.stripeSessionId = stripeSessionId;
	}

	public void setWalletPayment(String transactionHash, BigDecimal cryptoAmount) {
		this.walletTransactionHash = transactionHash;
		this.cryptoAmount = cryptoAmount;
		this.cryptoCurrency = "ETH";
		this.status = "paid";
	}

	public void markPaid() {
		this.status = "paid";
	}

	public void setCryptoQuote(BigDecimal cryptoAmount) {
		this.cryptoAmount = cryptoAmount;
		this.cryptoCurrency = "ETH";
	}

	public void markFailed() {
		this.status = "failed";
	}

	@PrePersist
	void onCreate() {
		Instant now = Instant.now();
		createdAt = now;
		updatedAt = now;
	}

	@PreUpdate
	void onUpdate() {
		updatedAt = Instant.now();
	}

	public String getMethod() {
		return method;
	}

	public String getStatus() {
		return status;
	}

	public BigDecimal getAmount() {
		return amount;
	}

	public String getStripeSessionId() {
		return stripeSessionId;
	}

	public String getWalletTransactionHash() {
		return walletTransactionHash;
	}

	public BigDecimal getCryptoAmount() {
		return cryptoAmount;
	}

	public String getCryptoCurrency() {
		return cryptoCurrency;
	}
}
