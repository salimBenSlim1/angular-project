package com.blockstripe.commerce;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import com.blockstripe.commerce.product.Product;
import com.blockstripe.commerce.product.ProductController;

@SpringBootTest
class DemoApplicationTests {

	@Autowired
	private ProductController products;

	@Test
	void contextLoads() {
	}

	@Test
	void servesSeededProductsFromPostgresAndFiltersByCategory() {
		List<Product> catalog = products.getProducts(null, null);
		assertThat(catalog.stream().map(Product::slug)).contains("arc-table-lamp");

		List<Product> lighting = products.getProducts("lighting", null);
		assertThat(lighting).isNotEmpty().allMatch(product -> product.category().equals("Lighting"));
	}

}
