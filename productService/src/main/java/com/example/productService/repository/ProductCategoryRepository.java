package com.example.productService.repository;

import com.example.productService.entity.ProductCategory;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProductCategoryRepository extends MongoRepository<ProductCategory, String> {
    List<ProductCategory> findByParentId(@Param("parentId") String parentId);
}
