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
    private Integer stockQuantity;
    private Double averageRating;
    private Integer totalReviews;
    private Integer warrantyMonths;
    private List<ProductAttributeResponse> attributes;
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
        private String name;
        private String value;
        private String image;
        private BigDecimal additionalPrice;
        private Integer stockQuantity;
    }

    public enum ProductStatus {
        ACTIVE, INACTIVE, DISCONTINUED
    }
}
