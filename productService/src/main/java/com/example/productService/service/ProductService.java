package com.example.productService.service;

import com.example.productService.dto.product.ProductRequest;
import com.example.productService.dto.product.ProductCreateResponse;
import com.example.productService.dto.product.ProductFilterRequest;
import com.example.productService.dto.product.ProductResponse;
import com.example.productService.dto.product.ProductSummaryResponse;
import org.springframework.data.domain.Page;

import java.util.List;

public interface ProductService {
    ProductCreateResponse create(ProductRequest request);

    List<ProductSummaryResponse> getAll();

    Long getHighestPrice(String brandId, String categoryId);

    Page<ProductSummaryResponse> search(ProductFilterRequest request);

    ProductResponse getById(String id);

    ProductResponse update(String id, ProductRequest request);

    void delete(String id);


}

