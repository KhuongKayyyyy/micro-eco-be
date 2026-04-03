package com.example.productService.mapper;

import com.example.productService.dto.brand.BrandRequest;
import com.example.productService.dto.brand.BrandResponse;
import com.example.productService.entity.Brand;

public class BrandMapper {
    public static Brand toEntity(BrandRequest request){
        return Brand.builder()
                .name(request.getName())
                .image(request.getImage())
                .build();
    }

    public static BrandResponse toResponse(Brand entity){
        return BrandResponse.builder()
                .id(entity.getId())
                .name(entity.getName())
                .image(entity.getImage())
                .build();
    }

    public static void updateEntity(Brand entity, BrandRequest request){
        entity.setName(request.getName());
        entity.setImage(request.getImage());
    }
}
