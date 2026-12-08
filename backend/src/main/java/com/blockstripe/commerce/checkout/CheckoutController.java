package com.blockstripe.commerce.checkout;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class CheckoutController {
	private final CheckoutService checkout;

	public CheckoutController(CheckoutService checkout) {
		this.checkout = checkout;
	}

	@GetMapping("/payment-config")
	public PaymentConfigResponse getPaymentConfig() {
		return checkout.getPaymentConfig();
	}

	@PostMapping("/orders")
	public CheckoutResponse createOrder(@Valid @RequestBody CreateOrderRequest request) {
		return checkout.createOrder(request);
	}

	@GetMapping("/orders/{orderNumber}")
	public OrderResponse getOrder(@PathVariable String orderNumber) {
		return checkout.getOrder(orderNumber);
	}

	@PostMapping("/orders/{orderNumber}/stripe/confirm")
	public OrderResponse confirmStripePayment(
			@PathVariable String orderNumber,
			@Valid @RequestBody StripeConfirmRequest request) {
		return checkout.confirmStripePayment(orderNumber, request.sessionId());
	}

	@PostMapping("/orders/{orderNumber}/wallet/confirm")
	public OrderResponse confirmWalletPayment(
			@PathVariable String orderNumber,
			@Valid @RequestBody WalletConfirmRequest request) {
		return checkout.confirmWalletPayment(orderNumber, request.transactionHash());
	}
}
