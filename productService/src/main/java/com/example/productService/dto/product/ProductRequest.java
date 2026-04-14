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
    private String videoURL;
    @NotBlank
    private String brandId;
    @NotBlank
    private String categoryId;
    private List<ProductAttributeRequest> attributes;
    private List<ProductVariantRequest> variants;
    private List<@NotBlank String> images;

    @Data
    public static class ProductAttributeRequest {
        @NotBlank
        private String name;
        @NotBlank
        private String value;
    }
    @Data
    public static class ProductVariantRequest {
        @NotBlank
        private String name;
        @NotBlank
        private String value;
        private String image;
    }
}

