package com.example.productService.dto.product_category;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ProductCategoryResponse {
    private String id;
    private String name;
    private String image;
    private String parentId;
}
