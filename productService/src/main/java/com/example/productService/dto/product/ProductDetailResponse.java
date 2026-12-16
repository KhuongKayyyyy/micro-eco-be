package com.example.productService.dto.product;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
public class ProductDetailResponse {
    private String id;
    private String name;
    private String description;
    private String videoURL;
    private BigDecimal listPrice;
    private BigDecimal salePrice;
    private BigDecimal discountPercent;
    private String brandId;
    private String brandName;
    private String categoryId;
    private String categoryName;
    private List<String> subCategoryIds;
    private String groupKey;
    private String configName;
    /** Other configurations of the same model (including this one). */
    private List<ConfigOption> configs;
    private Integer stockQuantity;
    private Double averageRating;
    private Integer totalReviews;
    private Integer warrantyMonths;
    private List<ProductAttributeResponse> attributes;
    /** Sellable SKUs of this configuration (one per colour). */
    private List<ProductVariantResponse> variants;
    private List<String> images;
    private ProductStatus status;

    @Data
    @Builder
    public static class ProductAttributeResponse {
        private String group;
        private String name;
        private String value;
    }

    @Data
    @Builder
    public static class ProductVariantResponse {
        private String sku;
        private String color;
        private BigDecimal price;
        private BigDecimal listPrice;
        private String image;
        /** price - product price (can be negative or zero). */
        private BigDecimal additionalPrice;
        private Integer stockQuantity;
    }

    @Data
    @Builder
    public static class ConfigOption {
        private String productId;
        private String configName;
        private BigDecimal price;
        private boolean selected;
    }

    public enum ProductStatus {
        ACTIVE, INACTIVE, DISCONTINUED
    }
}
