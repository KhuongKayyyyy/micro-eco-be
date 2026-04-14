package com.example.productService.mapper;

import com.example.productService.dto.brand.BrandResponse;
import com.example.productService.dto.product.ProductCreateResponse;
import com.example.productService.dto.product.ProductRequest;
import com.example.productService.dto.product.ProductResponse;
import com.example.productService.dto.product_category.ProductCategoryResponse;
import com.example.productService.entity.Product;

import java.util.List;

public class ProductMapper {
    public static Product toEntity(ProductRequest request) {
        return Product.builder()
                .name(request.getName())
                .description(request.getDescription())
                .price(request.getPrice())
                .brandId(request.getBrandId())
                .categoryId(request.getCategoryId())
                .attributes(toAttributeEntityList(request.getAttributes()))
                .images(request.getImages())
                .build();
    }

    public static ProductResponse toResponse(Product entity,
                                             BrandResponse brand,
                                             ProductCategoryResponse category) {
        return ProductResponse.builder()
                .id(entity.getId())
                .name(entity.getName())
                .description(entity.getDescription())
                .price(entity.getPrice())
                .brand(brand)
                .category(category)
                .attributes(toAttributeResponseList(entity.getAttributes()))
                .images(entity.getImages())
                .build();
    }

    public static ProductCreateResponse toCreateResponse(Product entity) {
        return ProductCreateResponse.builder()
                .id(entity.getId())
                .name(entity.getName())
                .description(entity.getDescription())
                .price(entity.getPrice())
                .brandId(entity.getBrandId())
                .categoryId(entity.getCategoryId())
                .attributes(toCreateAttributeResponseList(entity.getAttributes()))
                .images(entity.getImages())
                .build();
    }

    public static void updateEntity(Product entity, ProductRequest request) {
        entity.setName(request.getName());
        entity.setDescription(request.getDescription());
        entity.setPrice(request.getPrice());
        entity.setBrandId(request.getBrandId());
        entity.setCategoryId(request.getCategoryId());
        entity.setAttributes(toAttributeEntityList(request.getAttributes()));
        entity.setImages(request.getImages());
    }

    private static List<Product.ProductAttribute> toAttributeEntityList(
            List<ProductRequest.ProductAttributeRequest> attributes
    ) {
        if (attributes == null) {
            return null;
        }

        return attributes.stream()
                .map(attribute -> Product.ProductAttribute.builder()
                        .name(attribute.getName())
                        .value(attribute.getValue())
                        .build())
                .toList();
    }

    private static List<ProductResponse.ProductAttributeResponse> toAttributeResponseList(
            List<Product.ProductAttribute> attributes
    ) {
        if (attributes == null) {
            return null;
        }

        return attributes.stream()
                .map(attribute -> ProductResponse.ProductAttributeResponse.builder()
                        .name(attribute.getName())
                        .value(attribute.getValue())
                        .build())
                .toList();
    }

    private static List<ProductCreateResponse.ProductAttributeResponse> toCreateAttributeResponseList(
            List<Product.ProductAttribute> attributes
    ) {
        if (attributes == null) {
            return null;
        }

        return attributes.stream()
                .map(attribute -> ProductCreateResponse.ProductAttributeResponse.builder()
                        .name(attribute.getName())
                        .value(attribute.getValue())
                        .build())
                .toList();
    }
}

