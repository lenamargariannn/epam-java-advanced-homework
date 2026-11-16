package com.example.crud.product;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {

	List<Product> findByNameContainingIgnoreCaseOrderByIdAsc(String name);

	List<Product> findAllByOrderByIdAsc();

	long countByStock(int stock);

}
