package com.blockstripe.commerce.checkout;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriUtils;
import com.blockstripe.commerce.order.OrderEntity;
import com.blockstripe.commerce.order.OrderItemEntity;
import tools.jackson.databind.JsonNode;

@Component
public class StripeCheckoutGateway {
	private final RestClient stripe;
	private final String secretKey;
	private final String storefrontUrl;

	public StripeCheckoutGateway(
			@Value("${payments.stripe.secret-key:}") String secretKey,
			@Value("${store.frontend-url}") String storefrontUrl) {
		this.stripe = RestClient.builder().baseUrl("https://api.stripe.com").build();
		this.secretKey = secretKey;
		this.storefrontUrl = storefrontUrl.replaceAll("/+$", "");
	}

	public boolean isTestModeConfigured() {
		return secretKey.startsWith("sk_test_");
	}

	public StripeSession createSession(OrderEntity order) {
		requireTestMode();
		MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
		form.add("mode", "payment");
		form.add("payment_method_types[0]", "card");
		form.add("expires_at", Long.toString(order.getExpiresAt().getEpochSecond()));
		form.add("success_url", storefrontUrl + "/?order="
				+ UriUtils.encode(order.getOrderNumber(), StandardCharsets.UTF_8)
				+ "&session_id={CHECKOUT_SESSION_ID}");
		form.add("cancel_url", storefrontUrl + "/?checkout=cancelled&order="
				+ UriUtils.encode(order.getOrderNumber(), StandardCharsets.UTF_8));
		form.add("client_reference_id", order.getOrderNumber());
		form.add("metadata[order_number]", order.getOrderNumber());

		int lineIndex = 0;
		for (OrderItemEntity item : order.getItems()) {
			addLineItem(form, lineIndex++, item.getProductName(), item.getUnitPrice(), item.getQuantity());
		}
		if (order.getShippingTotal().signum() > 0) {
			addLineItem(form, lineIndex, "Shipping", order.getShippingTotal(), 1);
		}

		JsonNode response = stripe.post()
				.uri("/v1/checkout/sessions")
				.headers(headers -> headers.setBearerAuth(secretKey))
				.contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.body(form)
				.retrieve()
				.body(JsonNode.class);
		String sessionId = response == null ? null : response.path("id").asText(null);
		String checkoutUrl = response == null ? null : response.path("url").asText(null);
		if (sessionId == null || checkoutUrl == null) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Stripe did not return a checkout session.");
		}
		return new StripeSession(sessionId, checkoutUrl);
	}

	public boolean confirmsPaidSession(String sessionId, String expectedOrderNumber) {
		requireTestMode();
		if (sessionId == null || !sessionId.matches("cs_test_[a-zA-Z0-9_]+")) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid Stripe test session ID is required.");
		}
		JsonNode response = stripe.get()
				.uri("/v1/checkout/sessions/{id}", sessionId)
				.headers(headers -> headers.setBearerAuth(secretKey))
				.retrieve()
				.body(JsonNode.class);
		return response != null
				&& "paid".equals(response.path("payment_status").asText())
				&& expectedOrderNumber.equals(response.path("metadata").path("order_number").asText())
				&& expectedOrderNumber.equals(response.path("client_reference_id").asText());
	}

	private void addLineItem(
			MultiValueMap<String, String> form,
			int index,
			String name,
			BigDecimal unitPrice,
			int quantity) {
		String prefix = "line_items[" + index + "]";
		form.add(prefix + "[price_data][currency]", "usd");
		form.add(prefix + "[price_data][unit_amount]", unitPrice.movePointRight(2).longValueExact() + "");
		form.add(prefix + "[price_data][product_data][name]", name);
		form.add(prefix + "[quantity]", Integer.toString(quantity));
	}

	private void requireTestMode() {
		if (!isTestModeConfigured()) {
			throw new ResponseStatusException(
					HttpStatus.SERVICE_UNAVAILABLE,
					"Stripe is disabled. Configure a Stripe test-mode secret key (sk_test_...).");
		}
	}
}
