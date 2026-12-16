package com.example.productService.dto.product;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class ProductSummaryResponse {
    private String id;
    private String image;
    private String name;
    private BigDecimal price;
    private String description;
}

