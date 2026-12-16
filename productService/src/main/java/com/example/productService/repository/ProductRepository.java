package com.example.productService.repository;

import com.example.productService.entity.Product;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends MongoRepository<Product, String> {
	List<Product> findByCategoryId(String categoryId);

	List<Product> findByGroupKey(String groupKey);

	Optional<Product> findFirstByName(String name);

	Optional<Product> findFirstBySkusSku(String sku);
}
