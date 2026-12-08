package com.blockstripe.commerce.checkout;

import java.math.BigDecimal;

public record PaymentConfigResponse(
		boolean stripeEnabled,
		boolean walletEnabled,
		long chainId,
		String walletRpcUrl,
		String receiverAddress,
		BigDecimal usdPerEth) {
}
