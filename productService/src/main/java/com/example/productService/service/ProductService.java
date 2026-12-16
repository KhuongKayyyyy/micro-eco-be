package com.example.productService.service;

import com.example.productService.dto.internal.ProductSnapshotResponse;
import com.example.productService.dto.product.*;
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

    // New endpoints for e-commerce completeness
    ProductDetailResponse getDetailById(String id);

    List<ProductSummaryResponse> getByIds(List<String> ids);

    ProductSnapshotResponse getSnapshot(String productId);

    void updateStatus(String id, String status);

    SearchSuggestResponse suggest(String keyword);

    ProductCompareResponse compare(List<String> productIds);
}

