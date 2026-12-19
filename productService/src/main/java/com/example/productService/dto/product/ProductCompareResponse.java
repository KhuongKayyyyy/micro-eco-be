package com.example.productService.dto.product;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
public class ProductCompareResponse {
    private List<ProductCompareItem> products;

    @Data
    @Builder
    public static class ProductCompareItem {
        private String id;
        private String name;
        private String brandName;
        private String categoryId;
        private String categoryName;
        private BigDecimal price;
        private BigDecimal listPrice;
        private String thumbnail;
        private Double averageRating;
        private List<SkuItem> skus;
        private List<AttributeItem> attributes;
    }

    @Data
    @Builder
    public static class SkuItem {
        private String sku;
        private String color;
        private BigDecimal price;
        /** Available stock; null when InventoryService is unavailable. */
        private Integer stockQuantity;
    }

    @Data
    @Builder
    public static class AttributeItem {
        private String group;
        private String name;
        private String value;
    }
}
