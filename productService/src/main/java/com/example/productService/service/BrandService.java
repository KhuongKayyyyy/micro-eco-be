package com.example.productService.service;

import com.example.productService.dto.brand.BrandRequest;
import com.example.productService.dto.brand.BrandResponse;

import java.util.List;

public interface BrandService {
    BrandResponse create(BrandRequest request);

    List<BrandResponse> findAll();

    BrandResponse findById(String id);

    List<BrandResponse> findByCategoryId(String categoryId);

    BrandResponse update(String id,BrandRequest request);

    void delete(String id);
}
