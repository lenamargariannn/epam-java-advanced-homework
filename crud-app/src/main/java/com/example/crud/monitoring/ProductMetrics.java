package com.example.crud.monitoring;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

import com.example.crud.product.ProductRepository;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;

import org.springframework.stereotype.Component;

/**
 * Custom product metrics, exported at {@code /actuator/prometheus} as:
 * <ul>
 * <li>{@code products_operations_total{operation="create|update|delete"}}: successful write operations</li>
 * <li>{@code products_catalog_size}: number of products currently stored</li>
 * </ul>
 */
@Component
public class ProductMetrics {

	public enum Operation {

		CREATE, UPDATE, DELETE

	}

	private final Map<Operation, Counter> counters = new EnumMap<>(Operation.class);

	public ProductMetrics(MeterRegistry registry, ProductRepository repository) {
		for (Operation operation : Operation.values()) {
			counters.put(operation,
					Counter.builder("products.operations")
						.description("Successful product write operations")
						.tag("operation", operation.name().toLowerCase(Locale.ROOT))
						.register(registry));
		}
		Gauge.builder("products.catalog.size", repository, ProductRepository::count)
			.description("Number of products in the catalog")
			.register(registry);
	}

	public void recordOperation(Operation operation) {
		counters.get(operation).increment();
	}

}
