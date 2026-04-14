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
    @NotBlank
    private String brandId;
    @NotBlank
    private String categoryId;
    private List<ProductAttributeRequest> attributes;
    private List<@NotBlank String> images;

    @Data
    public static class ProductAttributeRequest {
        @NotBlank
        private String name;
        @NotBlank
        private String value;
    }
}

