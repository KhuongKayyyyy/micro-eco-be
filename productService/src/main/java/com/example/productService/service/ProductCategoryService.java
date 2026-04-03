package com.example.productService.service;

import com.example.productService.dto.product_category.ProductCategoryRequest;
import com.example.productService.dto.product_category.ProductCategoryResponse;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

public interface ProductCategoryService {
    ProductCategoryResponse create(ProductCategoryRequest request);

    List<ProductCategoryResponse> getAll();

    List<ProductCategoryResponse> findByParentId(@PathVariable String parentId);

    List<ProductCategoryResponse> findByParentIdIsNull();

    ProductCategoryResponse getById(String id);

    ProductCategoryResponse update(String id, ProductCategoryRequest request);

    void delete(String id);
}
