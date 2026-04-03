package com.example.productService.mapper;

import com.example.productService.dto.product_category.ProductCategoryRequest;
import com.example.productService.dto.product_category.ProductCategoryResponse;
import com.example.productService.entity.ProductCategory;

public class ProductCategoryMapper {
    public static ProductCategory toEntity(ProductCategoryRequest request) {
        return ProductCategory.builder()
                .name(request.getName())
                .image(request.getImage())
                .parentId(request.getParentId())
                .build();
    }

    public static ProductCategoryResponse toResponse(ProductCategory entity) {
        return ProductCategoryResponse.builder()
                .id(entity.getId())
                .name(entity.getName())
                .image(entity.getImage())
                .parentId(entity.getParentId())
                .build();
    }

    public static void updateEntity(ProductCategory entity, ProductCategoryRequest request) {
        entity.setName(request.getName());
        entity.setImage(request.getImage());
        entity.setParentId(request.getParentId());
    }
}
