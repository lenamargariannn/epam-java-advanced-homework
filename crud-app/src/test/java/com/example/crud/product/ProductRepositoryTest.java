package com.example.crud.product;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

/** Runs against the H2 database from the test profile, with the schema built by the Flyway migrations. */
@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ProductRepositoryTest {

	@Autowired
	private ProductRepository repository;

	@Autowired
	private TestEntityManager entityManager;

	@Test
	void savesProductAndSetsTimestamps() {
		Product saved = repository.saveAndFlush(new Product("Keyboard", "Mechanical", new BigDecimal("89.90"), 5));
		entityManager.clear();

		Product loaded = repository.findById(saved.getId()).orElseThrow();
		assertThat(loaded.getName()).isEqualTo("Keyboard");
		assertThat(loaded.getPrice()).isEqualByComparingTo("89.90");
		assertThat(loaded.getCreatedAt()).isNotNull();
		assertThat(loaded.getUpdatedAt()).isEqualTo(loaded.getCreatedAt());
	}

	@Test
	void findsByNameIgnoringCaseInIdOrder() {
		entityManager.persist(new Product("USB cable", null, new BigDecimal("4.99"), 10));
		entityManager.persist(new Product("Monitor", null, new BigDecimal("199.00"), 2));
		entityManager.persist(new Product("usb hub", null, new BigDecimal("15.00"), 0));

		assertThat(repository.findByNameContainingIgnoreCaseOrderByIdAsc("USB")).extracting(Product::getName)
			.containsExactly("USB cable", "usb hub");
	}

	@Test
	void countsOutOfStockProducts() {
		entityManager.persist(new Product("A", null, BigDecimal.ONE, 0));
		entityManager.persist(new Product("B", null, BigDecimal.ONE, 3));
		entityManager.persist(new Product("C", null, BigDecimal.ONE, 0));

		assertThat(repository.countByStock(0)).isEqualTo(2);
	}

}
