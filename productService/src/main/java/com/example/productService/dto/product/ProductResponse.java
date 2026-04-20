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
    private BrandResponse brand;
    private ProductCategoryResponse category;
    private List<ProductAttributeResponse> attributes;
    private List<ProductVariantResponse> variants;
    private List<String> images;

    @Data
    @Builder
    public static class ProductAttributeResponse {
        private String name;
        private String value;
    }

    @Data
    @Builder
    public static class ProductVariantResponse {
        private String name;
        private BigDecimal price;
        private String image;
    }
}

