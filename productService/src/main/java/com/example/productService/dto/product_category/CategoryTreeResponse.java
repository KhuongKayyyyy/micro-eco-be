package com.example.productService.dto.product_category;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class CategoryTreeResponse {
    private String id;
    private String name;
    private String slug;
    private String icon;
    private List<CategoryTreeResponse> children;
}
