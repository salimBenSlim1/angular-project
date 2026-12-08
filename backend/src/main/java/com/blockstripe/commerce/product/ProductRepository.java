package com.blockstripe.commerce.product;

import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<ProductEntity, Long> {
	List<ProductEntity> findAllByActiveTrueOrderByIdAsc();

	Optional<ProductEntity> findBySlugAndActiveTrue(String slug);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select product from ProductEntity product where product.slug = :slug and product.active = true")
	Optional<ProductEntity> findActiveForCheckout(@Param("slug") String slug);
}
