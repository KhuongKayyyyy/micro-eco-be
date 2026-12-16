package com.example.productService.dto.product;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class ProductRequest {
    @NotBlank
    private String name;
    private String description;
    private BigDecimal price;
    private BigDecimal listPrice;
    private String videoURL;
    private String link;
    @NotBlank
    private String brandId;
    @NotBlank
    private String categoryId;
    private List<String> subCategoryIds;
    private String groupKey;
    private String configName;
    private List<ProductAttributeRequest> attributes;
    private List<ProductSkuRequest> skus;
    private List<@NotBlank String> images;

    @Data
    public static class ProductAttributeRequest {
        private String group;
        @NotBlank
        private String name;
        @NotBlank
        private String value;
    }

    @Data
    public static class ProductSkuRequest {
        /** Optional; generated from the product id and colour when empty. */
        private String sku;
        private String color;
        private BigDecimal price;
        private BigDecimal listPrice;
        private String image;
    }
}
