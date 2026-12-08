package com.blockstripe.commerce.checkout;

import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;

@Component
public class GanacheRpcClient {
	private final RestClient rpc;
	private final AtomicLong requestId = new AtomicLong();

	public GanacheRpcClient(@Value("${payments.wallet.rpc-url}") String rpcUrl) {
		this.rpc = RestClient.builder().baseUrl(rpcUrl).build();
	}

	public void verifyPayment(String transactionHash, String receiverAddress, long expectedChainId, BigInteger expectedWei) {
		if (transactionHash == null || !transactionHash.matches("0x[a-fA-F0-9]{64}")) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid transaction hash is required.");
		}

		BigInteger chainId = parseHex(call("eth_chainId", List.of()).path("result").asText());
		if (!BigInteger.valueOf(expectedChainId).equals(chainId)) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The configured wallet RPC is on the wrong chain.");
		}

		JsonNode transaction = call("eth_getTransactionByHash", List.of(transactionHash)).path("result");
		if (transaction.isMissingNode() || transaction.isNull()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "The wallet transaction is not available on Ganache.");
		}
		String recipient = transaction.path("to").asText();
		BigInteger value = parseHex(transaction.path("value").asText());
		if (!receiverAddress.equalsIgnoreCase(recipient) || !expectedWei.equals(value)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "The transaction recipient or amount does not match this order.");
		}

		JsonNode receipt = call("eth_getTransactionReceipt", List.of(transactionHash)).path("result");
		if (receipt.isMissingNode() || receipt.isNull()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "The wallet transaction is not confirmed yet.");
		}
		if (!"0x1".equalsIgnoreCase(receipt.path("status").asText())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "The wallet transaction failed.");
		}
	}

	private JsonNode call(String method, List<String> params) {
		JsonNode response = rpc.post()
				.contentType(MediaType.APPLICATION_JSON)
				.body(Map.of(
						"jsonrpc", "2.0",
						"id", requestId.incrementAndGet(),
						"method", method,
						"params", params))
				.retrieve()
				.body(JsonNode.class);
		if (response == null || response.has("error")) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Ganache RPC returned an invalid response.");
		}
		return response;
	}

	private BigInteger parseHex(String value) {
		if (value == null || !value.matches("0x[0-9a-fA-F]+")) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Ganache returned an invalid hexadecimal value.");
		}
		return new BigInteger(value.substring(2), 16);
	}
}
