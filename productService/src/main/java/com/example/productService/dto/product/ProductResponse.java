package com.example.productService.dto.product;

import com.example.productService.dto.brand.BrandResponse;
import com.example.productService.dto.product_category.ProductCategoryResponse;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
public class ProductResponse {
    private String id;
    private String name;
    private String videoURL;
    private String description;
    private BigDecimal price;
    private BigDecimal listPrice;
    private BrandResponse brand;
    private ProductCategoryResponse category;
    private List<String> subCategoryIds;
    private String groupKey;
    private String configName;
    private List<ProductAttributeResponse> attributes;
    private List<ProductSkuResponse> skus;
    /**
     * Legacy colour list kept for existing clients (micro-eco-ui reads name / value / image).
     * Same content as {@link #skus}; value = price as string.
     */
    @Deprecated
    private List<ProductVariantResponse> variants;
    private List<String> images;

    @Data
    @Builder
    public static class ProductAttributeResponse {
        private String group;
        private String name;
        private String value;
    }

    @Data
    @Builder
    public static class ProductSkuResponse {
        private String sku;
        private String color;
        private BigDecimal price;
        private BigDecimal listPrice;
        private String image;
    }

    @Data
    @Builder
    public static class ProductVariantResponse {
        private String sku;
        private String name;
        private String value;
        private BigDecimal price;
        private String image;
    }
}
