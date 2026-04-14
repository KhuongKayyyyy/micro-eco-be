package com.example.productService.service;

import com.example.productService.dto.product.ProductRequest;
import com.example.productService.dto.product.ProductCreateResponse;
import com.example.productService.dto.product.ProductResponse;

import java.util.List;

public interface ProductService {
    ProductCreateResponse create(ProductRequest request);

    List<ProductResponse> getAll();

    ProductResponse getById(String id);

    ProductResponse update(String id, ProductRequest request);

    void delete(String id);
}

