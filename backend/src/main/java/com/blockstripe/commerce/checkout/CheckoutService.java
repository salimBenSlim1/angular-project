package com.blockstripe.commerce.checkout;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.blockstripe.commerce.order.CustomerEntity;
import com.blockstripe.commerce.order.CustomerRepository;
import com.blockstripe.commerce.order.OrderEntity;
import com.blockstripe.commerce.order.OrderItemEntity;
import com.blockstripe.commerce.order.OrderRepository;
import com.blockstripe.commerce.order.PaymentEntity;
import com.blockstripe.commerce.order.PaymentRepository;
import com.blockstripe.commerce.product.ProductEntity;
import com.blockstripe.commerce.product.ProductRepository;

@Service
public class CheckoutService {
	private static final BigDecimal FREE_SHIPPING_THRESHOLD = new BigDecimal("100.00");
	private static final BigDecimal SHIPPING_FEE = new BigDecimal("8.00");

	private final CustomerRepository customers;
	private final ProductRepository products;
	private final OrderRepository orders;
	private final PaymentRepository payments;
	private final StripeCheckoutGateway stripe;
	private final GanacheRpcClient ganache;
	private final String walletReceiver;
	private final String browserRpcUrl;
	private final long chainId;
	private final BigDecimal usdPerEth;

	public CheckoutService(
			CustomerRepository customers,
			ProductRepository products,
			OrderRepository orders,
			PaymentRepository payments,
			StripeCheckoutGateway stripe,
			GanacheRpcClient ganache,
			@Value("${payments.wallet.receiver-address:}") String walletReceiver,
			@Value("${payments.wallet.browser-rpc-url}") String browserRpcUrl,
			@Value("${payments.wallet.chain-id}") long chainId,
			@Value("${payments.wallet.usd-per-eth}") BigDecimal usdPerEth) {
		this.customers = customers;
		this.products = products;
		this.orders = orders;
		this.payments = payments;
		this.stripe = stripe;
		this.ganache = ganache;
		this.walletReceiver = walletReceiver;
		this.browserRpcUrl = browserRpcUrl;
		this.chainId = chainId;
		this.usdPerEth = usdPerEth;
	}

	@Transactional
	public CheckoutResponse createOrder(CreateOrderRequest request) {
		String paymentMethod = request.paymentMethod().trim().toLowerCase(Locale.ROOT);
		if (!paymentMethod.equals("stripe") && !paymentMethod.equals("wallet")) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose Stripe or MetaMask.");
		}
		if (paymentMethod.equals("stripe") && !stripe.isTestModeConfigured()) {
			throw new ResponseStatusException(
					HttpStatus.SERVICE_UNAVAILABLE,
					"Stripe is unavailable until a test-mode secret key is configured.");
		}
		if (paymentMethod.equals("wallet") && !walletEnabled()) {
			throw new ResponseStatusException(
					HttpStatus.SERVICE_UNAVAILABLE,
					"Ganache is unavailable until a wallet receiver address is configured.");
		}

		LinkedHashMap<String, Integer> quantities = new LinkedHashMap<>();
		for (CartLineRequest item : request.items()) {
			quantities.merge(item.slug().trim(), item.quantity(), Math::addExact);
		}

		List<ProductEntity> orderProducts = new ArrayList<>();
		BigDecimal subtotal = BigDecimal.ZERO;
		for (var entry : quantities.entrySet()) {
			ProductEntity product = products.findActiveForCheckout(entry.getKey())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "A cart product is no longer available."));
			if (product.getStockQuantity() < entry.getValue()) {
				throw new ResponseStatusException(HttpStatus.CONFLICT, product.getName() + " is out of stock.");
			}
			orderProducts.add(product);
			subtotal = subtotal.add(product.getPrice().multiply(BigDecimal.valueOf(entry.getValue())));
		}
		if (quantities.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The cart is empty.");
		}

		BigDecimal shipping = subtotal.compareTo(FREE_SHIPPING_THRESHOLD) >= 0
				? BigDecimal.ZERO.setScale(2)
				: SHIPPING_FEE;
		BigDecimal total = subtotal.add(shipping);
		String email = request.customerEmail().trim().toLowerCase(Locale.ROOT);
		CustomerEntity customer = customers.findByEmailIgnoreCase(email)
				.map(existing -> {
					existing.updateName(request.customerName().trim());
					return existing;
				})
				.orElseGet(() -> customers.save(new CustomerEntity(email, request.customerName().trim())));

		String orderNumber = "FM-" + UUID.randomUUID().toString().toUpperCase(Locale.ROOT);
		OrderEntity order = new OrderEntity(
				orderNumber,
				customer,
				request.shippingAddress().trim(),
				subtotal,
				shipping,
				total);
		for (int index = 0; index < orderProducts.size(); index++) {
			ProductEntity product = orderProducts.get(index);
			int quantity = quantities.get(product.getSlug());
			product.reduceStock(quantity);
			order.addItem(new OrderItemEntity(order, product, quantity));
		}
		PaymentEntity payment = new PaymentEntity(order, paymentMethod, total);
		if (paymentMethod.equals("wallet")) {
			payment.setCryptoQuote(total.divide(usdPerEth, 18, RoundingMode.CEILING));
		}
		order.setPayment(payment);
		orders.save(order);

		String checkoutUrl = null;
		if (paymentMethod.equals("stripe")) {
			StripeSession session = stripe.createSession(order);
			payment.setStripeSessionId(session.id());
			checkoutUrl = session.url();
		}
		return new CheckoutResponse(toResponse(order), checkoutUrl);
	}

	@Transactional(readOnly = true)
	public OrderResponse getOrder(String orderNumber) {
		return toResponse(findOrder(orderNumber));
	}

	@Transactional
	public OrderResponse confirmStripePayment(String orderNumber, String sessionId) {
		OrderEntity order = findOrder(orderNumber);
		PaymentEntity payment = order.getPayment();
		if (!"stripe".equals(payment.getMethod())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This order is not using Stripe.");
		}
		if ("paid".equals(order.getStatus())) {
			return toResponse(order);
		}
		if (!sessionId.equals(payment.getStripeSessionId())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "The Stripe session does not match this order.");
		}
		if (!stripe.confirmsPaidSession(sessionId, orderNumber)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Stripe has not confirmed payment for this order.");
		}
		markPaid(order, payment);
		return toResponse(order);
	}

	@Transactional
	public OrderResponse confirmWalletPayment(String orderNumber, String transactionHash) {
		OrderEntity order = findOrder(orderNumber);
		PaymentEntity payment = order.getPayment();
		if (!"wallet".equals(payment.getMethod())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This order is not using MetaMask.");
		}
		if ("paid".equals(order.getStatus())) {
			if (transactionHash.equalsIgnoreCase(payment.getWalletTransactionHash())) {
				return toResponse(order);
			}
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This order has already been paid.");
		}
		if (order.getExpiresAt().isBefore(Instant.now())) {
			throw new ResponseStatusException(HttpStatus.GONE, "This order has expired. Please start checkout again.");
		}
		if (payments.existsByWalletTransactionHash(transactionHash)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This wallet transaction was already used.");
		}
		BigInteger expectedWei = payment.getCryptoAmount()
				.movePointRight(18)
				.toBigIntegerExact();
		ganache.verifyPayment(transactionHash, walletReceiver, chainId, expectedWei);
		payment.setWalletPayment(transactionHash, payment.getCryptoAmount());
		order.markPaid();
		return toResponse(order);
	}

	public PaymentConfigResponse getPaymentConfig() {
		return new PaymentConfigResponse(
				stripe.isTestModeConfigured(),
				walletEnabled(),
				chainId,
				browserRpcUrl,
				walletReceiver,
				usdPerEth);
	}

	@Scheduled(fixedDelayString = "${orders.expiration-check-ms:60000}")
	@Transactional
	public void expireUnpaidOrders() {
		for (OrderEntity order : orders.findAllByStatusAndExpiresAtBefore("pending_payment", Instant.now())) {
			order.cancel();
			PaymentEntity payment = order.getPayment();
			if (payment != null) {
				payment.markFailed();
			}
			for (OrderItemEntity item : order.getItems()) {
				if (item.getProduct() != null) {
					item.getProduct().restoreStock(item.getQuantity());
				}
			}
		}
	}

	private void markPaid(OrderEntity order, PaymentEntity payment) {
		if (order.getExpiresAt().isBefore(Instant.now())) {
			throw new ResponseStatusException(HttpStatus.GONE, "This order has expired.");
		}
		order.markPaid();
		payment.markPaid();
	}

	private boolean walletEnabled() {
		return walletReceiver.matches("0x[a-fA-F0-9]{40}") && usdPerEth.signum() > 0;
	}

	private OrderEntity findOrder(String orderNumber) {
		return orders.findByOrderNumber(orderNumber)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found."));
	}

	private OrderResponse toResponse(OrderEntity order) {
		PaymentEntity payment = order.getPayment();
		List<OrderItemResponse> items = order.getItems().stream()
				.map(item -> new OrderItemResponse(
						item.getProductName(),
						item.getImageUrl(),
						item.getUnitPrice(),
						item.getQuantity(),
						item.getLineTotal()))
				.toList();
		return new OrderResponse(
				order.getOrderNumber(),
				order.getStatus(),
				payment.getStatus(),
				payment.getMethod(),
				order.getCustomer().getFullName(),
				order.getCustomer().getEmail(),
				order.getShippingAddress(),
				order.getCurrency(),
				order.getSubtotal(),
				order.getShippingTotal(),
				order.getTotal(),
				order.getCreatedAt(),
				items,
				payment.getWalletTransactionHash(),
				payment.getCryptoAmount() == null ? null : payment.getCryptoAmount().toPlainString(),
				payment.getCryptoCurrency());
	}
}
