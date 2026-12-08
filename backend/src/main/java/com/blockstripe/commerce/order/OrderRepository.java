package com.blockstripe.commerce.order;

import java.util.Optional;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<OrderEntity, Long> {
	Optional<OrderEntity> findByOrderNumber(String orderNumber);

	List<OrderEntity> findAllByStatusAndExpiresAtBefore(String status, Instant expiresAt);
}
