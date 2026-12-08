package com.blockstripe.commerce.checkout;

import jakarta.validation.constraints.NotBlank;

public record StripeConfirmRequest(@NotBlank String sessionId) {
}
