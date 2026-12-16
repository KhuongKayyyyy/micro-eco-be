package com.example.productService.dto.product;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
public class ProductCreateResponse {
    private String id;
    private String name;
    private String description;
    private BigDecimal price;
    private String brandId;
    private String categoryId;
    private String groupKey;
    private String configName;
    private List<ProductAttributeResponse> attributes;
    private List<ProductSkuResponse> skus;
    private List<String> images;

    @Data
    @Builder
    public static class ProductAttributeResponse {
        private String name;
        private String value;
    }

    @Data
    @Builder
    public static class ProductSkuResponse {
        private String sku;
        private String color;
        private BigDecimal price;
        private String image;
    }
}
