package com.example.productService.mapper;

import com.example.productService.dto.brand.BrandRequest;
import com.example.productService.dto.brand.BrandResponse;
import com.example.productService.entity.Brand;

import java.util.List;

public class BrandMapper {
    public static Brand toEntity(BrandRequest request){
        return Brand.builder()
                .name(request.getName())
                .image(request.getImage())
                .categoryIds(request.getCategoryIds() != null ? request.getCategoryIds() : List.of())
                .build();
    }

    public static BrandResponse toResponse(Brand entity){
        return BrandResponse.builder()
                .id(entity.getId())
                .name(entity.getName())
                .image(entity.getImage())
                .categoryIds(entity.getCategoryIds() != null ? entity.getCategoryIds() : List.of())
                .build();
    }

    public static void updateEntity(Brand entity, BrandRequest request){
        entity.setName(request.getName());
        entity.setImage(request.getImage());
        if (request.getCategoryIds() != null) {
            entity.setCategoryIds(request.getCategoryIds());
        }
    }
}
