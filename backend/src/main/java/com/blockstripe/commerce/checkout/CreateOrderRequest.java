package com.blockstripe.commerce.checkout;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

public record CreateOrderRequest(
		@NotBlank @Size(max = 160) String customerName,
		@NotBlank @Email @Size(max = 254) String customerEmail,
		@NotBlank @Size(max = 1000) String shippingAddress,
		@NotBlank String paymentMethod,
		@NotEmpty @Size(max = 50) List<@Valid CartLineRequest> items) {
}
