package com.example.productService.client.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/** Mirrors searchService {@code IndexProductRequest}. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchIndexProduct {
    private String productId;
    private String name;
    private String brandId;
    private String brandName;
    private String categoryId;
    private String categoryName;
    private String description;
    private BigDecimal price;
    private String thumbnail;
    private List<String> keywords;
}
