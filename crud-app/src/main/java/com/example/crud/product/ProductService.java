package com.example.crud.product;

import java.util.List;

import com.example.crud.monitoring.ProductMetrics;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ProductService {

	private final ProductRepository repository;

	private final ProductMetrics metrics;

	public ProductService(ProductRepository repository, ProductMetrics metrics) {
		this.repository = repository;
		this.metrics = metrics;
	}

	/** Returns all products, or only those whose name contains {@code nameFilter} when it is not blank. */
	public List<ProductResponse> findAll(String nameFilter) {
		List<Product> products = (nameFilter == null || nameFilter.isBlank()) ? repository.findAllByOrderByIdAsc()
				: repository.findByNameContainingIgnoreCaseOrderByIdAsc(nameFilter);
		return products.stream().map(ProductResponse::from).toList();
	}

	public ProductResponse findById(Long id) {
		return ProductResponse.from(getOrThrow(id));
	}

	@Transactional
	public ProductResponse create(ProductRequest request) {
		Product saved = repository
			.save(new Product(request.name(), request.description(), request.price(), request.stock()));
		metrics.recordOperation(ProductMetrics.Operation.CREATE);
		return ProductResponse.from(saved);
	}

	@Transactional
	public ProductResponse update(Long id, ProductRequest request) {
		Product product = getOrThrow(id);
		product.setName(request.name());
		product.setDescription(request.description());
		product.setPrice(request.price());
		product.setStock(request.stock());
		// flush so @PreUpdate sets updatedAt before the response is built
		Product saved = repository.saveAndFlush(product);
		metrics.recordOperation(ProductMetrics.Operation.UPDATE);
		return ProductResponse.from(saved);
	}

	@Transactional
	public void delete(Long id) {
		repository.delete(getOrThrow(id));
		metrics.recordOperation(ProductMetrics.Operation.DELETE);
	}

	private Product getOrThrow(Long id) {
		return repository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
	}

}
