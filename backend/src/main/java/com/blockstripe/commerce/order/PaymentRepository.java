package com.blockstripe.commerce.order;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<PaymentEntity, Long> {
	boolean existsByWalletTransactionHash(String walletTransactionHash);
}
