package com.example.productService.mapper;

import com.example.productService.dto.brand.BrandResponse;
import com.example.productService.dto.product.ProductCreateResponse;
import com.example.productService.dto.product.ProductRequest;
import com.example.productService.dto.product.ProductResponse;
import com.example.productService.dto.product.ProductSummaryResponse;
import com.example.productService.dto.product_category.ProductCategoryResponse;
import com.example.productService.entity.Product;

import java.util.List;

public class ProductMapper {
    public static Product toEntity(ProductRequest request) {
        return Product.builder()
                .name(request.getName())
                .description(request.getDescription())
                .price(request.getPrice())
                .videoURL(request.getVideoURL())
                .brandId(request.getBrandId())
                .categoryId(request.getCategoryId())
                .attributes(toAttributeEntityList(request.getAttributes()))
                .variants(toVariantEntityList(request.getVariants()))
                .images(request.getImages())
                .status(Product.ProductStatus.ACTIVE)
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
                .variants(toVariantResponseList(entity.getVariants()))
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
                .variants(toCreateVariantResponseList(entity.getVariants()))
                .images(entity.getImages())
                .build();
    }

    public static ProductSummaryResponse toSummaryResponse(Product entity) {
        return ProductSummaryResponse.builder()
                .id(entity.getId())
                .image(firstImage(entity.getImages()))
                .name(entity.getName())
                .price(entity.getPrice())
                .description(entity.getDescription())
                .build();
    }

    public static void updateEntity(Product entity, ProductRequest request) {
        entity.setName(request.getName());
        entity.setDescription(request.getDescription());
        entity.setPrice(request.getPrice());
        entity.setBrandId(request.getBrandId());
        entity.setCategoryId(request.getCategoryId());
        entity.setAttributes(toAttributeEntityList(request.getAttributes()));
        entity.setVariants(toVariantEntityList(request.getVariants()));
        entity.setImages(request.getImages());
    }

    private static List<Product.ProductAttribute> toAttributeEntityList(
            List<ProductRequest.ProductAttributeRequest> attributes
    ) {
        if (attributes == null) {
            return List.of();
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
            return List.of();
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
            return List.of();
        }

        return attributes.stream()
                .map(attribute -> ProductCreateResponse.ProductAttributeResponse.builder()
                        .name(attribute.getName())
                        .value(attribute.getValue())
                        .build())
                .toList();
    }

    private static List<Product.ProductVariant> toVariantEntityList(
            List<ProductRequest.ProductVariantRequest> variants
    ) {
        if (variants == null) {
            return List.of();
        }

        return variants.stream()
                .map(variant -> Product.ProductVariant.builder()
                        .name(variant.getName())
                        .price(variant.getPrice())
                        .image(variant.getImage())
                        .build())
                .toList();
    }

    private static List<ProductResponse.ProductVariantResponse> toVariantResponseList(
            List<Product.ProductVariant> variants
    ) {
        if (variants == null) {
            return List.of();
        }

        return variants.stream()
                .map(variant -> ProductResponse.ProductVariantResponse.builder()
                        .name(variant.getName())
                        .price(variant.getPrice())
                        .image(variant.getImage())
                        .build())
                .toList();
    }

    private static List<ProductCreateResponse.ProductVariantResponse> toCreateVariantResponseList(
            List<Product.ProductVariant> variants
    ) {
        if (variants == null) {
            return List.of();
        }

        return variants.stream()
                .map(variant -> ProductCreateResponse.ProductVariantResponse.builder()
                        .name(variant.getName())
                        .price(variant.getPrice())
                        .image(variant.getImage())
                        .build())
                .toList();
    }

    private static String firstImage(List<String> images) {
        if (images == null || images.isEmpty()) {
            return null;
        }

        return images.get(0);
    }
}
