package com.example.crud.monitoring;

import com.example.crud.product.ProductRepository;

import org.springframework.boot.health.contributor.AbstractHealthIndicator;
import org.springframework.boot.health.contributor.Health;
import org.springframework.stereotype.Component;

/**
 * Reports as {@code productCatalog} under {@code /actuator/health}. UP when the product table can be queried, with
 * the product count and out-of-stock count as details. DOWN (with the exception) when the query fails.
 */
@Component
public class ProductCatalogHealthIndicator extends AbstractHealthIndicator {

	private final ProductRepository repository;

	public ProductCatalogHealthIndicator(ProductRepository repository) {
		super("Product catalog health check failed");
		this.repository = repository;
	}

	@Override
	protected void doHealthCheck(Health.Builder builder) {
		builder.up().withDetail("products", repository.count()).withDetail("outOfStock", repository.countByStock(0));
	}

}
