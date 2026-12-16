package com.example.productService.mapper;

import com.example.productService.dto.brand.BrandResponse;
import com.example.productService.dto.product.ProductCreateResponse;
import com.example.productService.dto.product.ProductRequest;
import com.example.productService.dto.product.ProductResponse;
import com.example.productService.dto.product.ProductSummaryResponse;
import com.example.productService.dto.product_category.ProductCategoryResponse;
import com.example.productService.entity.Product;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

public class ProductMapper {
    public static Product toEntity(ProductRequest request) {
        return Product.builder()
                .name(request.getName())
                .description(request.getDescription())
                .price(request.getPrice())
                .listPrice(request.getListPrice())
                .videoURL(request.getVideoURL())
                .link(request.getLink())
                .brandId(request.getBrandId())
                .categoryId(request.getCategoryId())
                .subCategoryIds(request.getSubCategoryIds() != null ? request.getSubCategoryIds() : List.of())
                .groupKey(request.getGroupKey())
                .configName(request.getConfigName())
                .attributes(toAttributeEntityList(request.getAttributes()))
                .skus(toSkuEntityList(request.getSkus()))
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
                .videoURL(entity.getVideoURL())
                .description(entity.getDescription())
                .price(entity.getPrice())
                .listPrice(entity.getListPrice())
                .brand(brand)
                .category(category)
                .subCategoryIds(entity.getSubCategoryIds() != null ? entity.getSubCategoryIds() : List.of())
                .groupKey(entity.getGroupKey())
                .configName(entity.getConfigName())
                .attributes(toAttributeResponseList(entity.getAttributes()))
                .skus(toSkuResponseList(entity.getSkus()))
                .variants(toLegacyVariantList(entity.getSkus()))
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
                .groupKey(entity.getGroupKey())
                .configName(entity.getConfigName())
                .attributes(toCreateAttributeResponseList(entity.getAttributes()))
                .skus(skus(entity).stream()
                        .map(s -> ProductCreateResponse.ProductSkuResponse.builder()
                                .sku(s.getSku()).color(s.getColor()).price(s.getPrice()).image(s.getImage()).build())
                        .toList())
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
        entity.setListPrice(request.getListPrice());
        entity.setVideoURL(request.getVideoURL());
        if (request.getLink() != null) {
            entity.setLink(request.getLink());
        }
        entity.setBrandId(request.getBrandId());
        entity.setCategoryId(request.getCategoryId());
        if (request.getSubCategoryIds() != null) {
            entity.setSubCategoryIds(request.getSubCategoryIds());
        }
        if (request.getGroupKey() != null) {
            entity.setGroupKey(request.getGroupKey());
        }
        if (request.getConfigName() != null) {
            entity.setConfigName(request.getConfigName());
        }
        entity.setAttributes(toAttributeEntityList(request.getAttributes()));
        if (request.getSkus() != null) {
            entity.setSkus(toSkuEntityList(request.getSkus()));
        }
        entity.setImages(request.getImages());
    }

    /**
     * Fills missing SKU codes and guarantees at least one SKU (the default one) so that
     * cart / order / inventory always have a code to reference. Must be called after the id is known.
     */
    public static boolean ensureSkus(Product entity) {
        boolean changed = false;
        if (entity.getSkus() == null || entity.getSkus().isEmpty()) {
            entity.setSkus(new java.util.ArrayList<>(List.of(Product.ProductSku.builder()
                    .price(entity.getPrice())
                    .listPrice(entity.getListPrice())
                    .image(firstImage(entity.getImages()))
                    .build())));
            changed = true;
        }
        for (Product.ProductSku s : entity.getSkus()) {
            if (s.getSku() == null || s.getSku().isBlank()) {
                s.setSku(buildSku(entity.getId(), s.getColor()));
                changed = true;
            }
            if (s.getPrice() == null) {
                s.setPrice(entity.getPrice());
                changed = true;
            }
        }
        return changed;
    }

    public static String buildSku(String productId, String color) {
        String suffix = (color == null || color.isBlank()) ? "default" : slug(color);
        return productId + "-" + suffix;
    }

    public static String slug(String text) {
        String ascii = Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd').replace('Đ', 'D');
        String s = ascii.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        return s.isEmpty() ? "item" : s;
    }

    static List<Product.ProductSku> skus(Product entity) {
        return entity.getSkus() != null ? entity.getSkus() : List.of();
    }

    private static List<Product.ProductAttribute> toAttributeEntityList(
            List<ProductRequest.ProductAttributeRequest> attributes
    ) {
        if (attributes == null) {
            return List.of();
        }

        return attributes.stream()
                .map(attribute -> Product.ProductAttribute.builder()
                        .group(attribute.getGroup())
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
                        .group(attribute.getGroup())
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

    private static List<Product.ProductSku> toSkuEntityList(List<ProductRequest.ProductSkuRequest> skus) {
        if (skus == null) {
            return new java.util.ArrayList<>();
        }
        return new java.util.ArrayList<>(skus.stream()
                .map(s -> Product.ProductSku.builder()
                        .sku(s.getSku())
                        .color(s.getColor())
                        .price(s.getPrice())
                        .listPrice(s.getListPrice())
                        .image(s.getImage())
                        .build())
                .toList());
    }

    private static List<ProductResponse.ProductSkuResponse> toSkuResponseList(List<Product.ProductSku> skus) {
        if (skus == null) {
            return List.of();
        }
        return skus.stream()
                .map(s -> ProductResponse.ProductSkuResponse.builder()
                        .sku(s.getSku())
                        .color(s.getColor())
                        .price(s.getPrice())
                        .listPrice(s.getListPrice())
                        .image(s.getImage())
                        .build())
                .toList();
    }

    /** Colour SKUs in the shape older clients expect (name / value / image). */
    private static List<ProductResponse.ProductVariantResponse> toLegacyVariantList(List<Product.ProductSku> skus) {
        if (skus == null) {
            return List.of();
        }
        return skus.stream()
                .filter(s -> s.getColor() != null && !s.getColor().isBlank())
                .map(s -> ProductResponse.ProductVariantResponse.builder()
                        .sku(s.getSku())
                        .name(s.getColor())
                        .value(s.getPrice() != null ? s.getPrice().toPlainString() : null)
                        .price(s.getPrice())
                        .image(s.getImage())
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
