package com.example.crud.product;

import java.math.BigDecimal;
import java.time.Instant;

public record ProductResponse(Long id, String name, String description, BigDecimal price, int stock,
		Instant createdAt, Instant updatedAt) {

	static ProductResponse from(Product product) {
		return new ProductResponse(product.getId(), product.getName(), product.getDescription(), product.getPrice(),
				product.getStock(), product.getCreatedAt(), product.getUpdatedAt());
	}

}
