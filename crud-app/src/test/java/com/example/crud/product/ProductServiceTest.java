package com.example.crud.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import com.example.crud.monitoring.ProductMetrics;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

	@Mock
	private ProductRepository repository;

	private SimpleMeterRegistry meterRegistry;

	private ProductService service;

	@BeforeEach
	void setUp() {
		meterRegistry = new SimpleMeterRegistry();
		service = new ProductService(repository, new ProductMetrics(meterRegistry, repository));
	}

	@Test
	void findAllWithoutFilterReturnsEveryProduct() {
		given(repository.findAllByOrderByIdAsc()).willReturn(List.of(product("A"), product("B")));

		assertThat(service.findAll(null)).extracting(ProductResponse::name).containsExactly("A", "B");
		verify(repository, never()).findByNameContainingIgnoreCaseOrderByIdAsc(any());
	}

	@Test
	void findAllWithFilterSearchesByName() {
		given(repository.findByNameContainingIgnoreCaseOrderByIdAsc("cab")).willReturn(List.of(product("Cable")));

		assertThat(service.findAll("cab")).extracting(ProductResponse::name).containsExactly("Cable");
	}

	@Test
	void createSavesProductAndCountsOperation() {
		given(repository.save(any(Product.class))).willAnswer(invocation -> invocation.getArgument(0));

		ProductResponse created = service.create(new ProductRequest("Mouse", "Wireless", new BigDecimal("25.00"), 7));

		assertThat(created.name()).isEqualTo("Mouse");
		assertThat(created.stock()).isEqualTo(7);
		assertThat(operationCount("create")).isEqualTo(1.0);
	}

	@Test
	void updateChangesAllFields() {
		Product existing = product("Old");
		given(repository.findById(1L)).willReturn(Optional.of(existing));
		given(repository.saveAndFlush(existing)).willReturn(existing);

		ProductResponse updated = service.update(1L, new ProductRequest("New", "Desc", new BigDecimal("3.50"), 0));

		assertThat(updated.name()).isEqualTo("New");
		assertThat(updated.description()).isEqualTo("Desc");
		assertThat(updated.price()).isEqualByComparingTo("3.50");
		assertThat(updated.stock()).isZero();
		assertThat(operationCount("update")).isEqualTo(1.0);
	}

	@Test
	void updateOfMissingProductThrowsNotFound() {
		given(repository.findById(42L)).willReturn(Optional.empty());

		assertThatThrownBy(() -> service.update(42L, new ProductRequest("X", null, BigDecimal.ONE, 1)))
			.isInstanceOf(ProductNotFoundException.class)
			.hasMessage("Product 42 not found");
		assertThat(operationCount("update")).isZero();
	}

	@Test
	void deleteRemovesExistingProduct() {
		Product existing = product("Gone");
		given(repository.findById(1L)).willReturn(Optional.of(existing));

		service.delete(1L);

		verify(repository).delete(existing);
		assertThat(operationCount("delete")).isEqualTo(1.0);
	}

	@Test
	void deleteOfMissingProductThrowsNotFound() {
		given(repository.findById(9L)).willReturn(Optional.empty());

		assertThatThrownBy(() -> service.delete(9L)).isInstanceOf(ProductNotFoundException.class);
		verify(repository, never()).delete(any());
	}

	private double operationCount(String operation) {
		return meterRegistry.get("products.operations").tag("operation", operation).counter().count();
	}

	private static Product product(String name) {
		return new Product(name, null, BigDecimal.TEN, 1);
	}

}
