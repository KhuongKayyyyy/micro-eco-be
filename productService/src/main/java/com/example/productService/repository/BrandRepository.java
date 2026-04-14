package com.example.productService.repository;

import com.example.productService.entity.Brand;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface BrandRepository extends MongoRepository<Brand,String> {
	boolean existsByName(String name);
}
