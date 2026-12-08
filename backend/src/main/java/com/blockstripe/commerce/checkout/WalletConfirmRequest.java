package com.blockstripe.commerce.checkout;

import jakarta.validation.constraints.NotBlank;

public record WalletConfirmRequest(@NotBlank String transactionHash) {
}
